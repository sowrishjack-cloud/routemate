<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Helpers\Validator;
use RouteMate\Helpers\JWT;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class AuthController {
    private const OTP_EXPIRY_SECONDS = 300; // 5 minutes
    private const OTP_RESEND_COOLDOWN_SECONDS = 60; // 60-second cooldown
    private const OTP_MAX_ATTEMPTS = 5;
    private const OTP_MAX_SENDS_PER_HOUR = 5;

    private function normalizeEmail(string $raw): string {
        return strtolower(trim($raw));
    }

    private function isValidGmail(string $email): bool {
        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            return false;
        }
        return str_ends_with($email, '@gmail.com') || str_ends_with($email, '@googlemail.com');
    }

    private function enforceOtpRateLimit(PDO $db, string $email): void {
        $coolStmt = $db->prepare('
            SELECT TIMESTAMPDIFF(SECOND, last_sent_at, NOW()) AS elapsed_seconds
            FROM email_otps
            WHERE email = :email AND verified_at IS NULL
            ORDER BY id DESC
            LIMIT 1
        ');
        $coolStmt->execute(['email' => $email]);
        $coolRow = $coolStmt->fetch(PDO::FETCH_ASSOC);
        if ($coolRow && isset($coolRow['elapsed_seconds'])) {
            $elapsed = (int)$coolRow['elapsed_seconds'];
            if ($elapsed >= 0 && $elapsed < self::OTP_RESEND_COOLDOWN_SECONDS) {
                $remaining = self::OTP_RESEND_COOLDOWN_SECONDS - $elapsed;
                Response::error("Please wait {$remaining} seconds before requesting another OTP.", 429, [
                    'retry_after_seconds' => $remaining
                ]);
            }
        }

        $hourStmt = $db->prepare('
            SELECT COUNT(*) FROM email_otps
            WHERE email = :email AND created_at >= DATE_SUB(NOW(), INTERVAL 1 HOUR)
        ');
        $hourStmt->execute(['email' => $email]);
        if ((int)$hourStmt->fetchColumn() >= self::OTP_MAX_SENDS_PER_HOUR) {
            Response::error('Too many OTP requests for this Gmail address. Please try again after an hour.', 429);
        }
    }

    private function issueAndSendOtp(PDO $db, ?int $userId, string $email, string $fullName, ?array $pendingPayload = null): void {
        $otp = str_pad((string)random_int(0, 999999), 6, '0', STR_PAD_LEFT);
        $otpHash = password_hash($otp, PASSWORD_BCRYPT);
        $payloadJson = $pendingPayload !== null ? json_encode($pendingPayload) : null;

        $stmt = $db->prepare('
            INSERT INTO email_otps (user_id, email, otp_hash, pending_payload_json, attempts, max_attempts, expires_at, last_sent_at)
            VALUES (:user_id, :email, :otp_hash, :payload_json, 0, :max_attempts, DATE_ADD(NOW(), INTERVAL 5 MINUTE), NOW())
        ');
        $stmt->execute([
            'user_id' => $userId,
            'email' => $email,
            'otp_hash' => $otpHash,
            'payload_json' => $payloadJson,
            'max_attempts' => self::OTP_MAX_ATTEMPTS
        ]);

        \RouteMate\Services\SmtpMailer::sendOtpEmail($email, $fullName, $otp);
    }

    public function checkEmail(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $email = $this->normalizeEmail((string)($input['email'] ?? $_GET['email'] ?? ''));

        if (!$this->isValidGmail($email)) {
            Response::error('Please enter a valid personal Gmail address (@gmail.com).', 422);
        }

        $db = Database::getConnection();
        $stmt = $db->prepare('SELECT id, email_verified FROM users WHERE email = :email LIMIT 1');
        $stmt->execute(['email' => $email]);
        $existing = $stmt->fetch(PDO::FETCH_ASSOC);

        if ($existing) {
            $isVerified = (int)($existing['email_verified'] ?? 0) === 1;
            Response::success([
                'available' => false,
                'exists' => true,
                'email_verified' => $isVerified,
                'message' => $isVerified
                    ? 'This Gmail account is already registered. Please log in using your existing account.'
                    : 'This Gmail address has a pending registration. Please verify it with OTP.'
            ], $isVerified
                ? 'This Gmail account is already registered. Please log in using your existing account.'
                : 'Gmail verification pending');
        }

        Response::success([
            'available' => true,
            'exists' => false,
            'email_verified' => false,
            'message' => 'Gmail address is available'
        ], 'Gmail address is available');
    }

    public function register(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;

        // Support both "name" and "full_name"
        $fullName = trim((string)($input['name'] ?? $input['full_name'] ?? ''));
        $email = $this->normalizeEmail((string)($input['email'] ?? ''));
        $password = (string)($input['password'] ?? '');
        $phone = trim((string)($input['phone'] ?? $input['phone_number'] ?? ''));
        $firebaseIdToken = trim((string)($input['firebase_id_token'] ?? $input['id_token'] ?? ''));

        $validationErrors = [];
        if (strlen($fullName) < 2) {
            $validationErrors['name'] = 'Full name must be at least 2 characters';
        }
        if (!$this->isValidGmail($email)) {
            $validationErrors['email'] = 'A valid personal Gmail address (@gmail.com) is required';
        }
        if (strlen($password) < 6) {
            $validationErrors['password'] = 'Password must be at least 6 characters long';
        }

        if (!empty($validationErrors)) {
            Response::error('Validation failed', 422, $validationErrors);
        }

        if ($firebaseIdToken !== '') {
            try {
                $claims = \RouteMate\Services\FirebaseTokenVerifier::verifyIdToken($firebaseIdToken);
            } catch (\Throwable $tokErr) {
                Response::error($tokErr->getMessage(), 401);
            }

            $tokenEmail = $this->normalizeEmail((string)($claims['email'] ?? ''));
            $tokenVerified = ($claims['email_verified'] ?? false) === true;

            if (!$tokenVerified) {
                Response::error('Email not verified. Please click the verification link in your Gmail inbox.', 403);
            }
            if ($tokenEmail === '' || $tokenEmail !== $email) {
                Response::error('Authenticated Firebase Gmail does not match the registration Gmail address.', 403);
            }
        }

        $db = Database::getConnection();
        $passwordHash = password_hash($password, PASSWORD_BCRYPT);

        try {
            $db->beginTransaction();

            // Row lock to prevent duplicate simultaneous Gmail registrations
            $checkStmt = $db->prepare('SELECT id FROM users WHERE email = :email LIMIT 1 FOR UPDATE');
            $checkStmt->execute(['email' => $email]);
            if ($checkStmt->fetch()) {
                $db->rollBack();
                Response::error('This Gmail account is already registered. Please log in using your existing account.', 409);
            }

            $rawPhone = trim($phone);
            $normalizedPhone = null;
            if ($rawPhone !== '') {
                if (!\RouteMate\Helpers\ProfileValidator::isValidPhone($rawPhone)) {
                    $db->rollBack();
                    Response::error('Please enter a valid 10-digit mobile number', 422);
                }
                if (\RouteMate\Helpers\ProfileValidator::findDuplicatePhone($db, $rawPhone, 0)) {
                    $db->rollBack();
                    Response::error('This phone number is already associated with another account.', 409);
                }
                $normalizedPhone = \RouteMate\Helpers\ProfileValidator::normalizePhone($rawPhone);
            }

            $cityInput = trim((string)($input['city_state'] ?? $input['city'] ?? ''));
            $bioInput = trim((string)($input['bio'] ?? ''));

            $insUser = $db->prepare('
                INSERT INTO users (email, password_hash, full_name, phone_number, city_state, bio, avatar_url, email_verified, account_status)
                VALUES (:email, :password_hash, :full_name, :phone, :city, :bio, NULL, 1, "active")
            ');
            $insUser->execute([
                'email' => $email,
                'password_hash' => $passwordHash,
                'full_name' => $fullName,
                'phone' => $normalizedPhone,
                'city' => $cityInput !== '' ? $cityInput : null,
                'bio' => $bioInput !== '' ? $bioInput : null
            ]);
            $userId = (int)$db->lastInsertId();

            $db->commit();

            $token = JWT::generate([
                'user_id' => $userId,
                'email' => $email
            ]);

            Response::success([
                'token' => $token,
                'user' => [
                    'id' => $userId,
                    'name' => $fullName,
                    'full_name' => $fullName,
                    'email' => $email,
                    'phone' => $normalizedPhone,
                    'phone_number' => $normalizedPhone,
                    'city_state' => $cityInput !== '' ? $cityInput : null,
                    'bio' => $bioInput !== '' ? $bioInput : null,
                    'avatar_url' => null,
                    'is_verified' => false,
                    'email_verified' => true,
                    'account_status' => 'active',
                    'role' => 'user',
                    'profile_completed' => false
                ]
            ], 'Email successfully verified and account registered!', 201);
        } catch (\PDOException $pdoEx) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            if ((string)$pdoEx->getCode() === '23000') {
                Response::error('This Gmail account is already registered. Please log in using your existing account.', 409);
            }
            Response::serverError('Failed to register account', $pdoEx, 500);
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to register account', $e, 500);
        }
    }

    public function sendOtp(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $email = $this->normalizeEmail((string)($input['email'] ?? ''));

        if (!$this->isValidGmail($email)) {
            Response::error('A valid personal Gmail address (@gmail.com) is required', 422);
        }
        if (!\RouteMate\Services\SmtpMailer::isConfigured()) {
            Response::error('Email OTP service is not configured on the server. Please configure SMTP_USER and SMTP_PASS in backend/.env.', 503);
        }

        $db = Database::getConnection();
        $userStmt = $db->prepare('SELECT id, full_name, email_verified FROM users WHERE email = :email LIMIT 1');
        $userStmt->execute(['email' => $email]);
        $user = $userStmt->fetch(PDO::FETCH_ASSOC);

        if ($user && (int)($user['email_verified'] ?? 0) === 1) {
            Response::error('This Gmail account is already verified. Please log in.', 409);
        }

        $pendingPayload = null;
        $recipientName = $user ? (string)$user['full_name'] : 'Rider';
        $userId = $user ? (int)$user['id'] : null;

        if (!$user) {
            $pendStmt = $db->prepare('
                SELECT pending_payload_json
                FROM email_otps
                WHERE email = :email AND verified_at IS NULL AND pending_payload_json IS NOT NULL
                ORDER BY id DESC
                LIMIT 1
            ');
            $pendStmt->execute(['email' => $email]);
            $pendRow = $pendStmt->fetch(PDO::FETCH_ASSOC);
            if (!$pendRow || empty($pendRow['pending_payload_json'])) {
                Response::error('No pending registration found for this Gmail address. Please register first.', 404);
            }
            $pendingPayload = json_decode((string)$pendRow['pending_payload_json'], true);
            $recipientName = (string)($pendingPayload['full_name'] ?? 'Rider');
        }

        $this->enforceOtpRateLimit($db, $email);

        try {
            $db->beginTransaction();
            $this->issueAndSendOtp($db, $userId, $email, $recipientName, $pendingPayload);
            $db->commit();

            Response::success([
                'email' => $email,
                'expires_in_seconds' => self::OTP_EXPIRY_SECONDS,
                'resend_cooldown_seconds' => self::OTP_RESEND_COOLDOWN_SECONDS
            ], 'A new 6-digit OTP has been sent to your Gmail.');
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to send verification OTP: ' . $e->getMessage(), $e, 500);
        }
    }

    public function verifyOtp(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $email = $this->normalizeEmail((string)($input['email'] ?? ''));
        $otp = trim((string)($input['otp'] ?? ''));

        if (!$this->isValidGmail($email)) {
            Response::error('A valid Gmail address is required', 422);
        }
        if (!preg_match('/^\d{6}$/', $otp)) {
            Response::error('Please enter a valid 6-digit OTP', 422);
        }

        $db = Database::getConnection();

        try {
            $db->beginTransaction();

            $otpStmt = $db->prepare('
                SELECT id, user_id, otp_hash, pending_payload_json, attempts, max_attempts,
                       (NOW() > expires_at) AS is_expired
                FROM email_otps
                WHERE email = :email AND verified_at IS NULL
                ORDER BY id DESC
                LIMIT 1
                FOR UPDATE
            ');
            $otpStmt->execute(['email' => $email]);
            $otpRow = $otpStmt->fetch(PDO::FETCH_ASSOC);

            if (!$otpRow) {
                $db->rollBack();
                Response::error('No pending OTP found for this Gmail. Please request a new OTP.', 404);
            }

            $attempts = (int)$otpRow['attempts'];
            $maxAttempts = (int)$otpRow['max_attempts'];
            if ($attempts >= $maxAttempts) {
                $db->rollBack();
                Response::error('Maximum OTP attempts exceeded. Please request a new OTP.', 429);
            }

            if ((int)$otpRow['is_expired'] === 1) {
                $db->rollBack();
                Response::error('OTP has expired (valid for 5 minutes). Please tap Resend OTP.', 410);
            }

            if (!password_verify($otp, (string)$otpRow['otp_hash'])) {
                $newAttempts = $attempts + 1;
                $incStmt = $db->prepare('UPDATE email_otps SET attempts = :attempts WHERE id = :id');
                $incStmt->execute(['attempts' => $newAttempts, 'id' => (int)$otpRow['id']]);
                $db->commit();

                $left = max(0, $maxAttempts - $newAttempts);
                Response::error("Invalid OTP. {$left} attempt(s) remaining.", 422, [
                    'attempts_remaining' => $left
                ]);
            }

            // OTP matched: mark this OTP (and any older unverified OTPs for this email) as used
            $markOtp = $db->prepare('UPDATE email_otps SET verified_at = NOW() WHERE email = :email AND verified_at IS NULL');
            $markOtp->execute(['email' => $email]);

            $userStmt = $db->prepare('
                SELECT id, email, full_name, phone_number, age, city_state, bio, avatar_url, is_verified, role
                FROM users
                WHERE email = :email
                LIMIT 1
                FOR UPDATE
            ');
            $userStmt->execute(['email' => $email]);
            $user = $userStmt->fetch(PDO::FETCH_ASSOC);

            if (!$user) {
                // Create the user account ONLY after OTP verification succeeds
                $payload = !empty($otpRow['pending_payload_json'])
                    ? json_decode((string)$otpRow['pending_payload_json'], true)
                    : null;

                if (!$payload || empty($payload['password_hash']) || empty($payload['full_name'])) {
                    $db->rollBack();
                    Response::error('Registration session expired. Please register again.', 400);
                }

                $insUser = $db->prepare('
                    INSERT INTO users (email, password_hash, full_name, phone_number, city_state, bio, avatar_url, email_verified, account_status)
                    VALUES (:email, :password_hash, :full_name, :phone, :city, :bio, NULL, 1, "active")
                ');
                $insUser->execute([
                    'email' => $email,
                    'password_hash' => $payload['password_hash'],
                    'full_name' => $payload['full_name'],
                    'phone' => $payload['phone_number'] ?? null,
                    'city' => $payload['city_state'] ?? null,
                    'bio' => $payload['bio'] ?? null
                ]);
                $userId = (int)$db->lastInsertId();

                $user = [
                    'id' => $userId,
                    'email' => $email,
                    'full_name' => $payload['full_name'],
                    'phone_number' => $payload['phone_number'] ?? null,
                    'age' => null,
                    'city_state' => $payload['city_state'] ?? null,
                    'bio' => $payload['bio'] ?? null,
                    'avatar_url' => null,
                    'is_verified' => false,
                    'role' => 'user'
                ];
            } else {
                $userId = (int)$user['id'];
                $activate = $db->prepare('UPDATE users SET email_verified = 1, account_status = "active" WHERE id = :id');
                $activate->execute(['id' => $userId]);
            }

            $db->commit();

            $token = JWT::generate([
                'user_id' => $userId,
                'email' => $email
            ]);

            $user['id'] = $userId;
            $user['name'] = $user['full_name'];
            $user['phone'] = $user['phone_number'];
            $user['is_verified'] = (bool)($user['is_verified'] ?? false);
            $user['email_verified'] = true;
            $user['account_status'] = 'active';
            $user['role'] = !empty($user['role']) ? (string)$user['role'] : 'user';
            $user['avatar_url'] = \RouteMate\Helpers\ProfileValidator::resolvePublicAvatarUrl($user['avatar_url'] ?? null);
            $user['profile_completed'] = \RouteMate\Helpers\ProfileValidator::isUserProfileCompleted($db, $userId);

            Response::success([
                'token' => $token,
                'user' => $user
            ], 'Gmail verified and account registered successfully!');
        } catch (\PDOException $pdoEx) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            if ((string)$pdoEx->getCode() === '23000') {
                Response::error('This Gmail account is already registered. Please log in using your existing account.', 409);
            }
            Response::serverError('Failed to verify OTP', $pdoEx, 500);
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to verify OTP', $e, 500);
        }
    }

    public function login(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;

        $email = $this->normalizeEmail((string)($input['email'] ?? ''));
        $password = (string)($input['password'] ?? '');

        if (!filter_var($email, FILTER_VALIDATE_EMAIL) || empty($password)) {
            Response::error('Valid email and password are required', 422);
        }

        $db = Database::getConnection();
        $stmt = $db->prepare('
            SELECT id, email, password_hash, full_name, phone_number, age, city_state, bio, avatar_url, is_verified, email_verified, account_status, role 
            FROM users 
            WHERE email = :email 
            LIMIT 1
        ');
        $stmt->execute(['email' => $email]);
        $user = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$user || !password_verify($password, $user['password_hash'])) {
            Response::error('Invalid email or password', 401);
        }

        if (($user['account_status'] ?? 'active') === 'suspended') {
            Response::error('Your account has been suspended. Please contact support.', 403);
        }

        if ((int)($user['email_verified'] ?? 0) !== 1) {
            Response::error('Gmail not verified. Please verify your Gmail address with OTP before logging in.', 403, [
                'requires_otp_verification' => true,
                'email_verified' => false,
                'email' => $user['email']
            ]);
        }

        $token = JWT::generate([
            'user_id' => (int)$user['id'],
            'email' => $user['email']
        ]);

        unset($user['password_hash']);
        $user['id'] = (int)$user['id'];
        $user['name'] = $user['full_name'];
        $user['phone'] = $user['phone_number'];
        $user['is_verified'] = (bool)($user['is_verified'] ?? false);
        $user['email_verified'] = true;
        $user['account_status'] = (string)($user['account_status'] ?? 'active');
        $user['role'] = !empty($user['role']) ? (string)$user['role'] : 'user';
        $user['avatar_url'] = \RouteMate\Helpers\ProfileValidator::resolvePublicAvatarUrl($user['avatar_url'] ?? null);
        $user['profile_completed'] = \RouteMate\Helpers\ProfileValidator::isUserProfileCompleted($db, (int)$user['id']);

        Response::success([
            'token' => $token,
            'user' => $user
        ], 'Logged in successfully');
    }

    public function me(): void {
        $user = AuthMiddleware::authenticate(false);
        $db = Database::getConnection();
        $user['id'] = (int)$user['id'];
        $user['name'] = $user['full_name'] ?? '';
        $user['phone'] = $user['phone_number'] ?? '';
        $user['is_verified'] = (bool)($user['is_verified'] ?? false);
        $user['role'] = !empty($user['role']) ? (string)$user['role'] : 'user';
        $user['avatar_url'] = \RouteMate\Helpers\ProfileValidator::resolvePublicAvatarUrl($user['avatar_url'] ?? null);
        $user['profile_completed'] = \RouteMate\Helpers\ProfileValidator::isUserProfileCompleted($db, (int)$user['id']);
        Response::success(['user' => $user], 'Authenticated user profile');
    }

    public function refresh(): void {
        $token = AuthMiddleware::extractBearerToken();
        if (!$token) {
            $input = json_decode(file_get_contents('php://input'), true) ?: [];
            $candidate = trim((string)($input['token'] ?? ''));
            if ($candidate !== '' && $candidate !== 'guest_session_token') {
                $token = $candidate;
            }
        }

        if (!$token) {
            Response::error('Valid token required for refresh', 401);
        }

        $payload = JWT::verifyForRefresh($token);
        if (!$payload) {
            error_log('RouteMate Auth refresh failed: invalid or expired beyond grace window');
            Response::error('Session expired. Please log in again.', 401);
        }

        $db = Database::getConnection();
        if (JWT::isRevoked($db, $token)) {
            Response::error('Session has been logged out. Please log in again.', 401);
        }

        $stmt = $db->prepare('SELECT id, email, full_name, phone_number, age, city_state, bio, avatar_url, is_verified, role FROM users WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => (int)$payload['user_id']]);
        $user = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$user) {
            Response::error('User no longer exists', 401);
        }

        // Rotate: revoke previous token and issue a fresh signed JWT
        JWT::revokeToken($db, $token, (int)$user['id'], (int)($payload['exp'] ?? time()));

        $newToken = JWT::generate([
            'user_id' => (int)$user['id'],
            'email' => $user['email']
        ]);

        $user['id'] = (int)$user['id'];
        $user['name'] = $user['full_name'];
        $user['phone'] = $user['phone_number'];
        $user['is_verified'] = (bool)($user['is_verified'] ?? false);
        $user['role'] = !empty($user['role']) ? (string)$user['role'] : 'user';
        $user['avatar_url'] = \RouteMate\Helpers\ProfileValidator::resolvePublicAvatarUrl($user['avatar_url'] ?? null);
        $user['profile_completed'] = \RouteMate\Helpers\ProfileValidator::isUserProfileCompleted($db, (int)$user['id']);

        Response::success([
            'token' => $newToken,
            'user' => $user
        ], 'Token refreshed successfully');
    }

    public function logout(): void {
        $token = AuthMiddleware::extractBearerToken();
        if ($token) {
            $payload = JWT::verifyForRefresh($token);
            if ($payload && isset($payload['user_id'])) {
                $db = Database::getConnection();
                JWT::revokeToken($db, $token, (int)$payload['user_id'], (int)($payload['exp'] ?? time()));
            }
        }
        Response::success(null, 'Logged out successfully');
    }
}

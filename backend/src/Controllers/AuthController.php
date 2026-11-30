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
    public function register(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        // Support both "name" and "full_name"
        $fullName = trim((string)($input['name'] ?? $input['full_name'] ?? ''));
        $email = strtolower(trim((string)($input['email'] ?? '')));
        $password = (string)($input['password'] ?? '');
        $phone = trim((string)($input['phone'] ?? $input['phone_number'] ?? ''));

        $validationErrors = [];
        if (strlen($fullName) < 2) {
            $validationErrors['name'] = 'Full name must be at least 2 characters';
        }
        if (!filter_var($email, FILTER_VALIDATE_EMAIL)) {
            $validationErrors['email'] = 'A valid email address is required';
        }
        if (strlen($password) < 6) {
            $validationErrors['password'] = 'Password must be at least 6 characters long';
        }

        if (!empty($validationErrors)) {
            Response::error('Validation failed', 422, $validationErrors);
        }

        $db = Database::getConnection();

        // Check duplicate email
        $checkStmt = $db->prepare('SELECT id FROM users WHERE email = :email LIMIT 1');
        $checkStmt->execute(['email' => $email]);
        if ($checkStmt->fetch()) {
            Response::error('Email is already registered. Please log in.', 409);
        }

        $passwordHash = password_hash($password, PASSWORD_BCRYPT);

        try {
            $db->beginTransaction();

            $rawPhone = isset($phone) ? trim((string)$phone) : '';
            if ($rawPhone !== '') {
                if (!\RouteMate\Helpers\ProfileValidator::isValidPhone($rawPhone)) {
                    if ($db->inTransaction()) $db->rollBack();
                    Response::error('Please enter a valid 10-digit mobile number', 422);
                }
                if (\RouteMate\Helpers\ProfileValidator::findDuplicatePhone($db, $rawPhone, 0)) {
                    if ($db->inTransaction()) $db->rollBack();
                    Response::error('This phone number is already associated with another account.', 409);
                }
            }

            $cityInput = trim((string)($input['city_state'] ?? $input['city'] ?? ''));
            $bioInput = trim((string)($input['bio'] ?? ''));

            $insertStmt = $db->prepare('
                INSERT INTO users (email, password_hash, full_name, phone_number, city_state, bio, avatar_url)
                VALUES (:email, :password_hash, :full_name, :phone, :city, :bio, :avatar)
            ');
            $insertStmt->execute([
                'email' => $email,
                'password_hash' => $passwordHash,
                'full_name' => $fullName,
                'phone' => $rawPhone !== '' ? \RouteMate\Helpers\ProfileValidator::normalizePhone($rawPhone) : null,
                'city' => $cityInput !== '' ? $cityInput : null,
                'bio' => $bioInput !== '' ? $bioInput : null,
                'avatar' => null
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
                    'phone' => $rawPhone !== '' ? \RouteMate\Helpers\ProfileValidator::normalizePhone($rawPhone) : null,
                    'phone_number' => $rawPhone !== '' ? \RouteMate\Helpers\ProfileValidator::normalizePhone($rawPhone) : null,
                    'city_state' => $cityInput !== '' ? $cityInput : null,
                    'bio' => $bioInput !== '' ? $bioInput : null,
                    'avatar_url' => null,
                    'is_verified' => false,
                    'role' => 'user',
                    'profile_completed' => false
                ]
            ], 'Account registered successfully', 201);

        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to register account', $e, 500);
        }
    }

    public function login(): void {
        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        $email = strtolower(trim((string)($input['email'] ?? '')));
        $password = (string)($input['password'] ?? '');

        if (!filter_var($email, FILTER_VALIDATE_EMAIL) || empty($password)) {
            Response::error('Valid email and password are required', 422);
        }

        $db = Database::getConnection();
        $stmt = $db->prepare('
            SELECT id, email, password_hash, full_name, phone_number, age, city_state, bio, avatar_url, is_verified, role 
            FROM users 
            WHERE email = :email 
            LIMIT 1
        ');
        $stmt->execute(['email' => $email]);
        $user = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$user || !password_verify($password, $user['password_hash'])) {
            Response::error('Invalid email or password', 401);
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

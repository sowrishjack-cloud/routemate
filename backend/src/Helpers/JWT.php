<?php
declare(strict_types=1);

namespace RouteMate\Helpers;

use PDO;

class JWT {
    private static function getSecret(): string {
        $secret = trim((string)(getenv('JWT_SECRET') ?: ($_ENV['JWT_SECRET'] ?? '')));
        if ($secret === '' || strlen($secret) < 16 || str_starts_with($secret, 'CHANGE_ME')) {
            throw new \RuntimeException('JWT_SECRET environment variable is missing or insecure.');
        }
        return $secret;
    }

    private static function base64UrlEncode(string $data): string {
        return rtrim(strtr(base64_encode($data), '+/', '-_'), '=');
    }

    private static function base64UrlDecode(string $data): string {
        $remainder = strlen($data) % 4;
        if ($remainder > 0) {
            $data .= str_repeat('=', 4 - $remainder);
        }
        $decoded = base64_decode(strtr($data, '-_', '+/'), true);
        return $decoded === false ? '' : $decoded;
    }

    public static function generate(array $payload): string {
        $secret = self::getSecret();
        $exp = (int)(getenv('JWT_EXPIRATION') ?: ($_ENV['JWT_EXPIRATION'] ?? 604800));
        if ($exp <= 0) {
            $exp = 604800;
        }
        $issuer = trim((string)(getenv('JWT_ISSUER') ?: ($_ENV['JWT_ISSUER'] ?? 'RouteMateAuth')));

        $header = [
            'typ' => 'JWT',
            'alg' => 'HS256'
        ];

        $now = time();
        $payload['iss'] = $issuer;
        $payload['iat'] = $now;
        $payload['exp'] = $now + $exp;
        $payload['jti'] = bin2hex(random_bytes(16));

        $encodedHeader = self::base64UrlEncode((string)json_encode($header));
        $encodedPayload = self::base64UrlEncode((string)json_encode($payload));

        $signature = hash_hmac('sha256', "{$encodedHeader}.{$encodedPayload}", $secret, true);
        $encodedSignature = self::base64UrlEncode($signature);

        return "{$encodedHeader}.{$encodedPayload}.{$encodedSignature}";
    }

    public static function verify(string $token): ?array {
        $payload = self::verifyRaw($token, false);
        return $payload;
    }

    /**
     * Verifies HMAC signature even if exp has recently passed (within 30-day refresh grace).
     */
    public static function verifyForRefresh(string $token): ?array {
        return self::verifyRaw($token, true);
    }

    private static function verifyRaw(string $token, bool $allowGrace): ?array {
        $secret = self::getSecret();
        $parts = explode('.', trim($token));
        if (count($parts) !== 3) {
            return null;
        }

        [$headerB64, $payloadB64, $signatureB64] = $parts;
        if ($headerB64 === '' || $payloadB64 === '' || $signatureB64 === '') {
            return null;
        }

        $header = json_decode(self::base64UrlDecode($headerB64), true);
        if (!is_array($header) || ($header['alg'] ?? '') !== 'HS256' || (($header['typ'] ?? 'JWT') !== 'JWT')) {
            return null;
        }

        $expectedSig = hash_hmac('sha256', "{$headerB64}.{$payloadB64}", $secret, true);
        if (!hash_equals(self::base64UrlEncode($expectedSig), $signatureB64)) {
            return null;
        }

        $payload = json_decode(self::base64UrlDecode($payloadB64), true);
        if (!is_array($payload) || !isset($payload['user_id']) || !isset($payload['exp']) || !is_numeric($payload['exp'])) {
            return null;
        }

        $expectedIssuer = trim((string)(getenv('JWT_ISSUER') ?: ($_ENV['JWT_ISSUER'] ?? 'RouteMateAuth')));
        if ($expectedIssuer !== '' && ($payload['iss'] ?? '') !== $expectedIssuer) {
            return null;
        }

        $exp = (int)$payload['exp'];
        $now = time();
        if (!$allowGrace) {
            if ($exp < $now) {
                return null;
            }
        } else {
            if ($exp <= 0 || ($now - $exp) > 2592000) {
                return null;
            }
        }

        return $payload;
    }

    public static function revokeToken(PDO $db, string $token, int $userId, int $expiresAt): void {
        $clean = trim($token);
        if ($clean === '') {
            return;
        }
        $hash = hash('sha256', $clean);
        $expDate = date('Y-m-d H:i:s', max($expiresAt, time() + 60));
        try {
            $stmt = $db->prepare('
                INSERT IGNORE INTO revoked_tokens (token_hash, user_id, expires_at)
                VALUES (:hash, :uid, :exp)
            ');
            $stmt->execute([
                'hash' => $hash,
                'uid' => $userId,
                'exp' => $expDate
            ]);
            // Opportunistically prune already-expired blacklist rows
            $db->exec('DELETE FROM revoked_tokens WHERE expires_at < NOW()');
        } catch (\Throwable $e) {
            error_log('RouteMate revokeToken error: ' . $e->getMessage());
        }
    }

    public static function isRevoked(PDO $db, string $token): bool {
        $clean = trim($token);
        if ($clean === '') {
            return true;
        }
        $hash = hash('sha256', $clean);
        try {
            $stmt = $db->prepare('SELECT 1 FROM revoked_tokens WHERE token_hash = :hash LIMIT 1');
            $stmt->execute(['hash' => $hash]);
            return (bool)$stmt->fetchColumn();
        } catch (\Throwable $e) {
            // If table has not been created yet on an unmigrated instance, log and treat as non-revoked
            error_log('RouteMate isRevoked check warning: ' . $e->getMessage());
            return false;
        }
    }
}

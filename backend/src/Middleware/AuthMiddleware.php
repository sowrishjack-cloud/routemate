<?php
declare(strict_types=1);

namespace RouteMate\Middleware;

use RouteMate\Helpers\JWT;
use RouteMate\Helpers\Response;
use RouteMate\Config\Database;
use PDO;

class AuthMiddleware {
    public static function extractBearerToken(): ?string {
        $headers = function_exists('getallheaders') ? getallheaders() : [];
        if (empty($headers) && function_exists('apache_request_headers')) {
            $headers = apache_request_headers();
        }

        $authHeader = $headers['Authorization']
            ?? $headers['authorization']
            ?? $_SERVER['HTTP_AUTHORIZATION']
            ?? $_SERVER['REDIRECT_HTTP_AUTHORIZATION']
            ?? null;

        if (!$authHeader || !preg_match('/^\s*Bearer\s+(\S+)\s*$/i', (string)$authHeader, $matches)) {
            return null;
        }

        $token = trim($matches[1]);
        if ($token === '' || $token === 'guest_session_token') {
            return null;
        }
        return $token;
    }

    public static function authenticate(bool $optional = false): ?array {
        $token = self::extractBearerToken();

        if (!$token) {
            if ($optional) {
                return null;
            }
            Response::error('Authorization token is missing or invalid', 401);
        }

        $payload = JWT::verify($token);
        if (!$payload || !isset($payload['user_id'])) {
            if ($optional) {
                return null;
            }
            Response::error('Token is invalid or expired', 401);
        }

        $db = Database::getConnection();
        if (JWT::isRevoked($db, $token)) {
            if ($optional) {
                return null;
            }
            Response::error('Session has been logged out', 401);
        }

        $stmt = $db->prepare('SELECT id, email, full_name, phone_number, age, city_state, bio, avatar_url, is_verified, role FROM users WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => (int)$payload['user_id']]);
        $user = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$user) {
            if ($optional) {
                return null;
            }
            Response::error('User no longer exists', 401);
        }

        $user['id'] = (int)$user['id'];
        $user['is_verified'] = (bool)($user['is_verified'] ?? false);
        $user['role'] = !empty($user['role']) ? (string)$user['role'] : 'user';
        return $user;
    }
}

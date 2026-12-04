<?php
declare(strict_types=1);

namespace RouteMate\Services;

require_once dirname(__DIR__, 2) . '/config/env.php';

/**
 * Verifies Firebase Authentication ID Tokens (RS256 JWTs) on the PHP backend
 * using Google's official X.509 public certificates and OpenSSL.
 */
class FirebaseTokenVerifier {
    private const CERTS_URL = 'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com';

    public static function getProjectId(): string {
        $v = $_ENV['FIREBASE_PROJECT_ID'] ?? $_SERVER['FIREBASE_PROJECT_ID'] ?? getenv('FIREBASE_PROJECT_ID');
        return $v !== false && $v !== null ? trim((string)$v) : '';
    }

    /**
     * Verifies a Firebase ID token and returns decoded payload claims.
     * Throws \RuntimeException on any invalid, expired, or unconfigured token.
     */
    public static function verifyIdToken(string $idToken): array {
        $projectId = self::getProjectId();
        if ($projectId === '') {
            throw new \RuntimeException('FIREBASE_PROJECT_ID is not configured in backend/.env.');
        }

        $parts = explode('.', trim($idToken));
        if (count($parts) !== 3) {
            throw new \RuntimeException('Invalid Firebase ID token format.');
        }

        [$headerB64, $payloadB64, $sigB64] = $parts;
        $header = json_decode(self::base64UrlDecode($headerB64), true);
        $payload = json_decode(self::base64UrlDecode($payloadB64), true);
        $signature = self::base64UrlDecode($sigB64);

        if (!is_array($header) || !is_array($payload) || $signature === '') {
            throw new \RuntimeException('Malformed Firebase ID token.');
        }

        if (($header['alg'] ?? '') !== 'RS256' || empty($header['kid'])) {
            throw new \RuntimeException('Unsupported Firebase token algorithm or missing key ID.');
        }

        $certs = self::fetchPublicCerts();
        $kid = (string)$header['kid'];
        if (!isset($certs[$kid])) {
            throw new \RuntimeException('Firebase signing key not found (token may be invalid or rotated).');
        }

        $pubKey = @openssl_pkey_get_public($certs[$kid]);
        if (!$pubKey) {
            throw new \RuntimeException('Failed to parse Google public certificate.');
        }

        $signedInput = $headerB64 . '.' . $payloadB64;
        $ok = openssl_verify($signedInput, $signature, $pubKey, OPENSSL_ALGO_SHA256);
        if ($ok !== 1) {
            throw new \RuntimeException('Invalid Firebase ID token signature.');
        }

        $now = time();
        $exp = (int)($payload['exp'] ?? 0);
        $iat = (int)($payload['iat'] ?? 0);
        $authTime = (int)($payload['auth_time'] ?? 0);
        $aud = (string)($payload['aud'] ?? '');
        $iss = (string)($payload['iss'] ?? '');
        $sub = (string)($payload['sub'] ?? '');

        if ($exp <= $now) {
            throw new \RuntimeException('Firebase verification session expired. Please verify again.');
        }
        if ($iat > $now + 300 || $authTime > $now + 300) {
            throw new \RuntimeException('Firebase token issued-at timestamp is invalid.');
        }
        if ($aud !== $projectId) {
            throw new \RuntimeException('Firebase token audience does not match this RouteMate project.');
        }
        if ($iss !== 'https://securetoken.google.com/' . $projectId) {
            throw new \RuntimeException('Firebase token issuer is invalid.');
        }
        if ($sub === '') {
            throw new \RuntimeException('Firebase token subject (uid) is missing.');
        }

        return $payload;
    }

    private static function fetchPublicCerts(): array {
        $cacheFile = dirname(__DIR__, 2) . '/storage/firebase_certs_cache.json';
        if (is_file($cacheFile) && (time() - (int)@filemtime($cacheFile)) < 3600) {
            $cached = json_decode((string)@file_get_contents($cacheFile), true);
            if (is_array($cached) && !empty($cached)) {
                return $cached;
            }
        }

        $ch = curl_init(self::CERTS_URL);
        curl_setopt_array($ch, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_TIMEOUT => 10,
            CURLOPT_SSL_VERIFYPEER => true,
        ]);
        $body = curl_exec($ch);
        $httpCode = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE);
        curl_close($ch);

        if (!is_string($body) || $httpCode !== 200) {
            throw new \RuntimeException('Unable to fetch Google Firebase public certificates.');
        }

        $certs = json_decode($body, true);
        if (!is_array($certs) || empty($certs)) {
            throw new \RuntimeException('Invalid response from Google Firebase certificate endpoint.');
        }

        @file_put_contents($cacheFile, $body);
        return $certs;
    }

    private static function base64UrlDecode(string $data): string {
        $padded = strtr($data, '-_', '+/');
        $rem = strlen($padded) % 4;
        if ($rem > 0) {
            $padded .= str_repeat('=', 4 - $rem);
        }
        $decoded = base64_decode($padded, true);
        return $decoded !== false ? $decoded : '';
    }
}

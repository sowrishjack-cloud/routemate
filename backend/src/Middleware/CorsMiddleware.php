<?php
declare(strict_types=1);

namespace RouteMate\Middleware;

class CorsMiddleware {
    public static function handle(): void {
        $configuredOrigin = trim((string)(getenv('APP_CORS_ORIGIN') ?: ($_ENV['APP_CORS_ORIGIN'] ?? '')));
        $env = trim((string)(getenv('APP_ENV') ?: ($_ENV['APP_ENV'] ?? 'production')));
        $requestOrigin = $_SERVER['HTTP_ORIGIN'] ?? '';

        if ($configuredOrigin !== '') {
            $allowed = array_map('trim', explode(',', $configuredOrigin));
            if ($requestOrigin !== '' && in_array($requestOrigin, $allowed, true)) {
                header('Access-Control-Allow-Origin: ' . $requestOrigin);
                header('Vary: Origin');
            }
        } elseif ($env !== 'production' && $requestOrigin !== '') {
            header('Access-Control-Allow-Origin: ' . $requestOrigin);
            header('Vary: Origin');
        }

        header('Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS');
        header('Access-Control-Allow-Headers: Content-Type, Authorization, X-Requested-With');

        if (($_SERVER['REQUEST_METHOD'] ?? '') === 'OPTIONS') {
            http_response_code(204);
            exit;
        }
    }
}

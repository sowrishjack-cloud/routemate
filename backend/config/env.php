<?php
declare(strict_types=1);

/**
 * Centralized .env loader (idempotent, loads once per request using absolute path).
 */
if (!defined('ROUTEMATE_ENV_LOADED')) {
    define('ROUTEMATE_ENV_LOADED', true);

    $candidates = array_unique(array_filter([
        dirname(__DIR__) . DIRECTORY_SEPARATOR . '.env',
        dirname(__DIR__, 2) . DIRECTORY_SEPARATOR . '.env',
        getcwd() . DIRECTORY_SEPARATOR . '.env',
        getcwd() . DIRECTORY_SEPARATOR . '..' . DIRECTORY_SEPARATOR . '.env',
        isset($_SERVER['DOCUMENT_ROOT']) ? $_SERVER['DOCUMENT_ROOT'] . DIRECTORY_SEPARATOR . '.env' : null,
        isset($_SERVER['DOCUMENT_ROOT']) ? $_SERVER['DOCUMENT_ROOT'] . DIRECTORY_SEPARATOR . '..' . DIRECTORY_SEPARATOR . '.env' : null,
    ]));

    $envFile = null;
    foreach ($candidates as $candidate) {
        if ($candidate && is_file($candidate) && is_readable($candidate)) {
            $envFile = $candidate;
            break;
        }
    }

    $envFound = ($envFile !== null);

    if ($envFound) {
        $lines = file($envFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) ?: [];
        foreach ($lines as $line) {
            $line = trim($line);
            if ($line === '' || str_starts_with($line, '#') || !str_contains($line, '=')) {
                continue;
            }
            [$key, $val] = explode('=', $line, 2);
            $key = trim($key);
            $val = trim($val);
            if ($val !== '' && ($val[0] === '"' || $val[0] === "'")) {
                $quote = $val[0];
                if (str_ends_with($val, $quote) && strlen($val) >= 2) {
                    $val = substr($val, 1, -1);
                }
            } else {
                $hashPos = strpos($val, ' #');
                if ($hashPos !== false) {
                    $val = trim(substr($val, 0, $hashPos));
                }
            }
            putenv("{$key}={$val}");
            $_ENV[$key] = $val;
            $_SERVER[$key] = $val;
        }
    }

    $hasSmtpUser = trim((string)($_ENV['SMTP_USER'] ?? $_SERVER['SMTP_USER'] ?? getenv('SMTP_USER') ?: '')) !== '';
    $hasSmtpPass = trim((string)($_ENV['SMTP_PASS'] ?? $_SERVER['SMTP_PASS'] ?? getenv('SMTP_PASS') ?: '')) !== '';
    error_log(sprintf(
        'RouteMate env init: env_found=%s (%s), smtp_user_loaded=%s, smtp_pass_loaded=%s',
        $envFound ? 'true' : 'false',
        $envFile ?: 'none',
        $hasSmtpUser ? 'true' : 'false',
        $hasSmtpPass ? 'true' : 'false'
    ));
}

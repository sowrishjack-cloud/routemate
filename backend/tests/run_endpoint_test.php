<?php
declare(strict_types=1);

error_reporting(E_ALL);
ini_set('display_errors', '1');

$scriptDir = dirname(__DIR__);

spl_autoload_register(function ($class) use ($scriptDir) {
    $prefix = 'RouteMate\\';
    if (strncmp($prefix, $class, strlen($prefix)) !== 0) return;
    $relativeClass = substr($class, strlen($prefix));
    if (strncmp('Config\\', $relativeClass, 7) === 0) {
        $file = $scriptDir . '/config/' . str_replace('\\', '/', substr($relativeClass, 7)) . '.php';
    } else {
        $file = $scriptDir . '/src/' . str_replace('\\', '/', $relativeClass) . '.php';
    }
    if (file_exists($file)) require_once $file;
});

// Load .env
$lines = @file($scriptDir . '/.env', FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) ?: [];
foreach ($lines as $line) {
    $line = trim($line);
    if ($line === '' || str_starts_with($line, '#')) continue;
    if (str_contains($line, '=')) {
        [$k, $v] = explode('=', $line, 2);
        putenv(trim($k) . '=' . trim($v));
        $_ENV[trim($k)] = trim($v);
    }
}

$method = $argv[1] ?? 'getSuggestions';
$token = $argv[2] ?? null;
$arg = isset($argv[3]) ? (int)$argv[3] : null;

if ($token && $token !== 'null') {
    $_SERVER['HTTP_AUTHORIZATION'] = 'Bearer ' . $token;
}
$_SERVER['REQUEST_METHOD'] = 'POST';

$controller = new \RouteMate\Controllers\AiController();
if ($arg !== null) {
    $controller->{$method}($arg);
} else {
    $controller->{$method}();
}

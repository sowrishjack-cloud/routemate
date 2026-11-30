<?php
declare(strict_types=1);

namespace RouteMate\Config;

use PDO;
use PDOException;

class Database {
    private static ?PDO $instance = null;

    public static function getConnection(): PDO {
        if (self::$instance === null) {
            $host = getenv('DB_HOST') ?: ($_ENV['DB_HOST'] ?? '127.0.0.1');
            $port = getenv('DB_PORT') ?: ($_ENV['DB_PORT'] ?? '3306');
            $database = getenv('DB_DATABASE') ?: ($_ENV['DB_DATABASE'] ?? 'routemate_db');
            $username = getenv('DB_USERNAME') ?: ($_ENV['DB_USERNAME'] ?? 'root');
            $rawPass = getenv('DB_PASSWORD');
            $password = $rawPass !== false ? $rawPass : ($_ENV['DB_PASSWORD'] ?? '');

            $dsn = "mysql:host={$host};port={$port};dbname={$database};charset=utf8mb4";
            $options = [
                PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
                PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
                PDO::ATTR_EMULATE_PREPARES => false,
                PDO::MYSQL_ATTR_INIT_COMMAND => "SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci"
            ];

            try {
                self::$instance = new PDO($dsn, $username, $password, $options);
            } catch (PDOException $e) {
                error_log("RouteMate DB connection error ({$host}:{$port}/{$database}): " . $e->getMessage());
                if (!headers_sent()) {
                    http_response_code(500);
                    header('Content-Type: application/json; charset=UTF-8');
                }
                echo json_encode([
                    'status' => 'error',
                    'message' => 'Service temporarily unavailable. Please try again shortly.'
                ], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
                exit;
            }
        }

        return self::$instance;
    }

    // Instance method compatibility
    public function connect(): PDO {
        return self::getConnection();
    }
}

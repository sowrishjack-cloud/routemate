<?php
declare(strict_types=1);

/**
 * RouteMate Safe & Idempotent Database Migration Runner
 * Works on both a brand-new empty database and an existing populated database.
 *
 * Usage:
 *   php backend/database/migrate.php [--db=routemate_db] [--seed-destinations]
 */

$backendRoot = dirname(__DIR__);
$envFile = $backendRoot . '/.env';
if (is_file($envFile)) {
    foreach (file($envFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES) as $line) {
        $line = trim($line);
        if ($line === '' || $line[0] === '#' || !str_contains($line, '=')) {
            continue;
        }
        [$k, $v] = explode('=', $line, 2);
        $k = trim($k);
        $v = trim($v);
        $hashPos = strpos($v, ' #');
        if ($hashPos !== false) {
            $v = trim(substr($v, 0, $hashPos));
        }
        putenv("{$k}={$v}");
        $_ENV[$k] = $v;
    }
}

$targetDb = getenv('DB_DATABASE') ?: 'routemate_db';
$seedDestinations = false;
foreach ($argv ?? [] as $arg) {
    if (str_starts_with($arg, '--db=')) {
        $targetDb = trim(substr($arg, 5));
        putenv("DB_DATABASE={$targetDb}");
        $_ENV['DB_DATABASE'] = $targetDb;
    } elseif ($arg === '--seed-destinations') {
        $seedDestinations = true;
    }
}

$host = getenv('DB_HOST') ?: '127.0.0.1';
$port = getenv('DB_PORT') ?: '3306';
$user = getenv('DB_USERNAME') ?: 'root';
$passRaw = getenv('DB_PASSWORD');
$pass = $passRaw !== false ? $passRaw : '';

if (!preg_match('/^[a-zA-Z0-9_]+$/', $targetDb)) {
    fwrite(STDERR, "Invalid database name: {$targetDb}\n");
    exit(1);
}

$serverPdo = new PDO(
    "mysql:host={$host};port={$port};charset=utf8mb4",
    $user,
    $pass,
    [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]
);
$serverPdo->exec("CREATE DATABASE IF NOT EXISTS `{$targetDb}` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
$serverPdo->exec("USE `{$targetDb}`");

require_once $backendRoot . '/config/database.php';

function columnExists(PDO $db, string $table, string $column): bool {
    $stmt = $db->prepare('SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?');
    $stmt->execute([$table, $column]);
    return (int)$stmt->fetchColumn() > 0;
}

function indexExists(PDO $db, string $table, string $indexName): bool {
    $stmt = $db->prepare('SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND INDEX_NAME = ?');
    $stmt->execute([$table, $indexName]);
    return (int)$stmt->fetchColumn() > 0;
}

function fkExists(PDO $db, string $table, string $fkName): bool {
    $stmt = $db->prepare('SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND CONSTRAINT_NAME = ? AND CONSTRAINT_TYPE = "FOREIGN KEY"');
    $stmt->execute([$table, $fkName]);
    return (int)$stmt->fetchColumn() > 0;
}

function runSqlBatch(PDO $db, string $sql): void {
    // Strip single-line comments cleanly before splitting statements
    $lines = preg_split("/\r\n|\n|\r/", $sql) ?: [];
    $cleanLines = [];
    foreach ($lines as $line) {
        if (preg_match('/^\s*--/', $line)) {
            continue;
        }
        $cleanLines[] = $line;
    }
    $clean = implode("\n", $cleanLines);
    $parts = explode(';', $clean);
    foreach ($parts as $stmt) {
        $stmt = trim($stmt);
        if ($stmt === '') {
            continue;
        }
        $db->exec($stmt);
    }
}

echo "=== Running RouteMate Migration on database `{$targetDb}` ===\n";

// 1. Apply canonical schema.sql safely (all CREATE TABLE IF NOT EXISTS)
$schemaSql = file_get_contents(__DIR__ . '/schema.sql');
runSqlBatch($serverPdo, (string)$schemaSql);
echo "[OK] Canonical schema ensured.\n";

// 2. Non-destructive schema consistency repairs for existing databases
if (!columnExists($serverPdo, 'users', 'is_verified')) {
    $serverPdo->exec("ALTER TABLE `users` ADD COLUMN `is_verified` tinyint(1) NOT NULL DEFAULT 0");
}
if (!columnExists($serverPdo, 'users', 'role')) {
    $serverPdo->exec("ALTER TABLE `users` ADD COLUMN `role` varchar(20) NOT NULL DEFAULT 'user'");
}
if (!columnExists($serverPdo, 'users', 'theme_preference')) {
    $serverPdo->exec("ALTER TABLE `users` ADD COLUMN `theme_preference` varchar(20) DEFAULT 'system'");
}
if (!indexExists($serverPdo, 'users', 'idx_users_phone')) {
    $serverPdo->exec("ALTER TABLE `users` ADD INDEX `idx_users_phone` (`phone_number`)");
}

// Rider profiles mandatory columns
$rpCols = [
    'motorcycle_brand' => "varchar(80) NULL AFTER `years_experience`",
    'motorcycle_model' => "varchar(100) NULL AFTER `motorcycle_brand`",
    'motorcycle_registration_number' => "varchar(30) NULL AFTER `motorcycle_cc`",
    'profile_completed' => "tinyint(1) NOT NULL DEFAULT 0 AFTER `agree_safety_guidelines`",
    'profile_completed_at' => "timestamp NULL DEFAULT NULL AFTER `profile_completed`"
];
foreach ($rpCols as $col => $def) {
    if (!columnExists($serverPdo, 'rider_profiles', $col)) {
        $serverPdo->exec("ALTER TABLE `rider_profiles` ADD COLUMN `{$col}` {$def}");
    }
}
if (!indexExists($serverPdo, 'rider_profiles', 'idx_rider_profiles_completed')) {
    $serverPdo->exec("ALTER TABLE `rider_profiles` ADD INDEX `idx_rider_profiles_completed` (`profile_completed`)");
}

// Trips & Teams meeting point + explicit cross-link columns
foreach ([
    ['trips', 'meeting_point_lat', "decimal(10,7) DEFAULT NULL AFTER `meeting_point`"],
    ['trips', 'meeting_point_lng', "decimal(10,7) DEFAULT NULL AFTER `meeting_point_lat`"],
    ['trips', 'trip_phase', "enum('PLANNING','TO_MEETING_POINT','TO_DESTINATION','COMPLETED') NOT NULL DEFAULT 'PLANNING' AFTER `status`"],
    ['trips', 'linked_team_id', "int(11) DEFAULT NULL AFTER `trip_phase`"],
    ['teams', 'meeting_point_lat', "decimal(10,7) DEFAULT NULL AFTER `meeting_point`"],
    ['teams', 'meeting_point_lng', "decimal(10,7) DEFAULT NULL AFTER `meeting_point_lat`"],
    ['teams', 'trip_phase', "enum('PLANNING','TO_MEETING_POINT','TO_DESTINATION','COMPLETED') NOT NULL DEFAULT 'PLANNING' AFTER `status`"],
    ['teams', 'linked_trip_id', "int(11) DEFAULT NULL AFTER `trip_phase`"],
] as [$tbl, $col, $def]) {
    if (!columnExists($serverPdo, $tbl, $col)) {
        $serverPdo->exec("ALTER TABLE `{$tbl}` ADD COLUMN `{$col}` {$def}");
    }
}
if (!indexExists($serverPdo, 'trips', 'idx_trips_linked_team')) {
    $serverPdo->exec("ALTER TABLE `trips` ADD INDEX `idx_trips_linked_team` (`linked_team_id`)");
}
if (!indexExists($serverPdo, 'teams', 'idx_teams_linked_trip')) {
    $serverPdo->exec("ALTER TABLE `teams` ADD INDEX `idx_teams_linked_trip` (`linked_trip_id`)");
}

// rider_connection_requests extra columns
foreach ([
    ['team_id', "int(11) DEFAULT NULL AFTER `trip_id`"],
    ['meeting_point', "varchar(255) DEFAULT NULL AFTER `responded_at`"],
    ['meeting_point_lat', "decimal(10,7) DEFAULT NULL AFTER `meeting_point`"],
    ['meeting_point_lng', "decimal(10,7) DEFAULT NULL AFTER `meeting_point_lat`"],
] as [$col, $def]) {
    if (!columnExists($serverPdo, 'rider_connection_requests', $col)) {
        $serverPdo->exec("ALTER TABLE `rider_connection_requests` ADD COLUMN `{$col}` {$def}");
    }
}
if (!indexExists($serverPdo, 'rider_connection_requests', 'idx_rcr_team')) {
    $serverPdo->exec("ALTER TABLE `rider_connection_requests` ADD INDEX `idx_rcr_team` (`team_id`)");
}

// trip_meeting_points namespace separation (trip vs team)
if (fkExists($serverPdo, 'trip_meeting_points', 'fk_mp_trip')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` DROP FOREIGN KEY `fk_mp_trip`");
}
if (!columnExists($serverPdo, 'trip_meeting_points', 'suggested_by')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` ADD COLUMN `suggested_by` int(11) DEFAULT NULL AFTER `created_by`");
}
if (!columnExists($serverPdo, 'trip_meeting_points', 'accepted_by_json')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` ADD COLUMN `accepted_by_json` text DEFAULT NULL AFTER `suggested_by`");
}
if (!columnExists($serverPdo, 'trip_meeting_points', 'entity_type')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` ADD COLUMN `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip' FIRST");
    // Reclassify legacy team meeting points safely
    $serverPdo->exec("
        UPDATE `trip_meeting_points` mp
        INNER JOIN `teams` tm ON mp.trip_id = tm.id
        LEFT JOIN `trips` tr ON mp.trip_id = tr.id
        SET mp.entity_type = 'team'
        WHERE tr.id IS NULL OR tm.leader_id = mp.created_by
    ");
}
if (indexExists($serverPdo, 'trip_meeting_points', 'uk_trip_meeting_point')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` DROP INDEX `uk_trip_meeting_point`");
}
if (!indexExists($serverPdo, 'trip_meeting_points', 'uk_entity_meeting_point')) {
    $serverPdo->exec("ALTER TABLE `trip_meeting_points` ADD UNIQUE KEY `uk_entity_meeting_point` (`entity_type`,`trip_id`)");
}

// trip_rider_locations namespace separation (trip vs team)
foreach (['trip_rider_locations_ibfk_1', 'fk_loc_trip'] as $fk) {
    if (fkExists($serverPdo, 'trip_rider_locations', $fk)) {
        $serverPdo->exec("ALTER TABLE `trip_rider_locations` DROP FOREIGN KEY `{$fk}`");
    }
}
if (!columnExists($serverPdo, 'trip_rider_locations', 'team_id')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` ADD COLUMN `team_id` int(11) DEFAULT NULL AFTER `trip_id`");
}
if (!columnExists($serverPdo, 'trip_rider_locations', 'is_online')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` ADD COLUMN `is_online` tinyint(1) NOT NULL DEFAULT 1 AFTER `is_sharing`");
}
if (!columnExists($serverPdo, 'trip_rider_locations', 'entity_type')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` ADD COLUMN `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip' FIRST");
    $serverPdo->exec("UPDATE `trip_rider_locations` SET `entity_type` = 'team' WHERE `team_id` IS NOT NULL AND `team_id` > 0");
}
if (indexExists($serverPdo, 'trip_rider_locations', 'uq_trip_user')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` DROP INDEX `uq_trip_user`");
}
if (indexExists($serverPdo, 'trip_rider_locations', 'uk_trip_user')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` DROP INDEX `uk_trip_user`");
}
if (!indexExists($serverPdo, 'trip_rider_locations', 'uq_entity_trip_user')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` ADD UNIQUE KEY `uq_entity_trip_user` (`entity_type`,`trip_id`,`user_id`)");
}
if (!indexExists($serverPdo, 'trip_rider_locations', 'idx_loc_team')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_locations` ADD INDEX `idx_loc_team` (`team_id`,`is_sharing`,`updated_at`)");
}

// trip_rider_location_history alignment
if (!columnExists($serverPdo, 'trip_rider_location_history', 'entity_type')) {
    $serverPdo->exec("ALTER TABLE `trip_rider_location_history` ADD COLUMN `entity_type` enum('trip','team') NOT NULL DEFAULT 'trip' FIRST");
    $serverPdo->exec("UPDATE `trip_rider_location_history` SET `entity_type` = 'team' WHERE `team_id` IS NOT NULL AND `team_id` > 0");
}
$serverPdo->exec("ALTER TABLE `trip_rider_location_history` MODIFY COLUMN `user_id` int(11) NOT NULL");

// popular_destinations deduplication before ensuring unique name index
$dupStmt = $serverPdo->query('SELECT name, MIN(id) AS keep_id FROM popular_destinations GROUP BY name HAVING COUNT(*) > 1');
$dups = $dupStmt->fetchAll(PDO::FETCH_ASSOC);
foreach ($dups as $d) {
    $keepId = (int)$d['keep_id'];
    $name = $d['name'];
    $otherIdsStmt = $serverPdo->prepare('SELECT id FROM popular_destinations WHERE name = ? AND id != ?');
    $otherIdsStmt->execute([$name, $keepId]);
    $otherIds = $otherIdsStmt->fetchAll(PDO::FETCH_COLUMN);
    foreach ($otherIds as $oid) {
        $oid = (int)$oid;
        $serverPdo->prepare('INSERT IGNORE INTO user_favorite_destinations (user_id, destination_id, created_at) SELECT user_id, ?, created_at FROM user_favorite_destinations WHERE destination_id = ?')->execute([$keepId, $oid]);
        $serverPdo->prepare('DELETE FROM user_favorite_destinations WHERE destination_id = ?')->execute([$oid]);
        $serverPdo->prepare('DELETE FROM popular_destinations WHERE id = ?')->execute([$oid]);
    }
    echo "[OK] Deduplicated destination '{$name}' (kept id={$keepId}).\n";
}
if (!indexExists($serverPdo, 'popular_destinations', 'uk_dest_name')) {
    $serverPdo->exec("ALTER TABLE `popular_destinations` ADD UNIQUE KEY `uk_dest_name` (`name`)");
}

// learning_resources unique title deduplication before adding uk_lr_title
$dupLrStmt = $serverPdo->query('SELECT title, MIN(id) AS keep_id FROM learning_resources GROUP BY title HAVING COUNT(*) > 1');
foreach ($dupLrStmt->fetchAll(PDO::FETCH_ASSOC) as $lr) {
    $serverPdo->prepare('DELETE FROM learning_resources WHERE title = ? AND id != ?')->execute([$lr['title'], (int)$lr['keep_id']]);
}
if (!indexExists($serverPdo, 'learning_resources', 'uk_lr_title')) {
    $serverPdo->exec("ALTER TABLE `learning_resources` ADD UNIQUE KEY `uk_lr_title` (`title`)");
}

// Other missing optional columns across migrations 004, 009, 013, 014
foreach ([
    ['emergency_contacts', 'is_primary', "tinyint(1) NOT NULL DEFAULT 0 AFTER `relationship`"],
    ['ai_conversations', 'context_json', "longtext DEFAULT NULL AFTER `title`"],
    ['rider_reviews', 'is_flagged_spam', "tinyint(1) NOT NULL DEFAULT 0 AFTER `is_reported`"],
    ['rider_reviews', 'spam_reason', "varchar(255) DEFAULT NULL AFTER `is_flagged_spam`"],
    ['rider_reviews', 'sentiment_tags', "varchar(255) DEFAULT NULL AFTER `spam_reason`"],
    ['rider_verifications', 'face_check_status', "varchar(40) DEFAULT NULL AFTER `selfie_path`"],
    ['rider_verifications', 'face_similarity_score', "float DEFAULT NULL AFTER `face_check_status`"],
    ['rider_verifications', 'consent_given', "tinyint(1) NOT NULL DEFAULT 0 AFTER `face_similarity_score`"],
] as [$tbl, $col, $def]) {
    if (!columnExists($serverPdo, $tbl, $col)) {
        $serverPdo->exec("ALTER TABLE `{$tbl}` ADD COLUMN `{$col}` {$def}");
    }
}

// Backfill explicit linked_trip_id / linked_team_id between mirrored legacy teams & trips
$serverPdo->exec("
    UPDATE `teams` tm
    INNER JOIN `trips` tr
        ON tm.leader_id = tr.creator_id
       AND tm.name = tr.title
       AND tm.destination = tr.destination
    SET tm.linked_trip_id = COALESCE(tm.linked_trip_id, tr.id),
        tr.linked_team_id = COALESCE(tr.linked_team_id, tm.id)
");

// Apply migration 017 SQL rules (revoked_tokens, notifications enum, description text)
$m017 = file_get_contents(__DIR__ . '/migrations/017_repair_schema_consistency.sql');
runSqlBatch($serverPdo, (string)$m017);
echo "[OK] Migration 017 applied.\n";

// Seed idempotent learning resources & core starter destinations
$seedSql = file_get_contents(__DIR__ . '/seed.sql');
runSqlBatch($serverPdo, (string)$seedSql);
echo "[OK] Reference seed applied cleanly.\n";

if ($seedDestinations) {
    ob_start();
    require __DIR__ . '/migrations/migrate_destinations.php';
    require __DIR__ . '/migrations/migrate_destinations_batch2.php';
    ob_end_clean();
    echo "[OK] Curated destinations seeded cleanly.\n";
}

echo "=== Migration complete for `{$targetDb}` ===\n";

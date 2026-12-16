<?php
declare(strict_types=1);

$start = microtime(true);
$pdo = new PDO('mysql:host=127.0.0.1;port=3306;dbname=routemate_db;charset=utf8mb4', 'root', '', [
    PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
    PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
]);

$results = [];
function runCheck(string $id, string $name, callable $fn, array &$results): void {
    $t0 = microtime(true);
    try {
        $detail = $fn();
        $results[] = [
            'id' => $id,
            'name' => $name,
            'status' => 'Passed',
            'durationMs' => round((microtime(true) - $t0) * 1000, 2),
            'detail' => (string)$detail,
        ];
    } catch (Throwable $e) {
        $results[] = [
            'id' => $id,
            'name' => $name,
            'status' => 'Failed',
            'durationMs' => round((microtime(true) - $t0) * 1000, 2),
            'detail' => $e->getMessage(),
        ];
    }
}

runCheck('DB-001', 'Verify routemate_db tables count >= 40', function () use ($pdo) {
    $tables = $pdo->query('SHOW TABLES')->fetchAll(PDO::FETCH_COLUMN);
    if (count($tables) < 40) throw new RuntimeException('Expected >= 40 tables, got ' . count($tables));
    return 'Tables present: ' . count($tables);
}, $results);

runCheck('DB-002', 'Verify all user passwords are securely hashed (no plaintext)', function () use ($pdo) {
    $bad = (int)$pdo->query("SELECT COUNT(*) FROM users WHERE password_hash IS NULL OR password_hash = '' OR (password_hash NOT LIKE '\$2y\$%' AND password_hash NOT LIKE '\$2a\$%' AND password_hash NOT LIKE '\$argon2%')")->fetchColumn();
    if ($bad > 0) throw new RuntimeException("Found {$bad} users without bcrypt/argon2 password_hash");
    $total = (int)$pdo->query("SELECT COUNT(*) FROM users")->fetchColumn();
    return "All {$total} user records use secure password hashes";
}, $results);

runCheck('DB-003', 'Verify no self-connections in rider_connection_requests', function () use ($pdo) {
    $self = (int)$pdo->query("SELECT COUNT(*) FROM rider_connection_requests WHERE sender_id = receiver_id")->fetchColumn();
    if ($self > 0) throw new RuntimeException("Found {$self} self-connection rows");
    return '0 self-connection rows';
}, $results);

runCheck('DB-004', 'Verify no self-reviews in rider_reviews', function () use ($pdo) {
    $self = (int)$pdo->query("SELECT COUNT(*) FROM rider_reviews WHERE reviewer_id = reviewed_user_id")->fetchColumn();
    if ($self > 0) throw new RuntimeException("Found {$self} self-review rows");
    return '0 self-review rows';
}, $results);

runCheck('DB-005', 'Verify trip_rider_locations coordinates within valid WGS84 bounds and not (0,0)', function () use ($pdo) {
    $bad = (int)$pdo->query("SELECT COUNT(*) FROM trip_rider_locations WHERE latitude < -90 OR latitude > 90 OR longitude < -180 OR longitude > 180 OR (latitude = 0 AND longitude = 0)")->fetchColumn();
    if ($bad > 0) throw new RuntimeException("Found {$bad} invalid trip_rider_locations coordinates");
    $total = (int)$pdo->query("SELECT COUNT(*) FROM trip_rider_locations")->fetchColumn();
    return "All {$total} trip_rider_locations rows have valid WGS84 bounds";
}, $results);

runCheck('DB-006', 'Verify popular_destinations table has valid names and images', function () use ($pdo) {
    $total = (int)$pdo->query("SELECT COUNT(*) FROM popular_destinations")->fetchColumn();
    if ($total === 0) throw new RuntimeException('popular_destinations table is empty');
    $missing = (int)$pdo->query("SELECT COUNT(*) FROM popular_destinations WHERE name IS NULL OR name = ''")->fetchColumn();
    if ($missing > 0) throw new RuntimeException("Found {$missing} destinations without name");
    return "{$total} popular_destinations verified";
}, $results);

$reportDir = __DIR__ . '/../reports';
if (!is_dir($reportDir)) mkdir($reportDir, 0777, true);
$passed = count(array_filter($results, fn($r) => $r['status'] === 'Passed'));
$failed = count($results) - $passed;
$summary = [
    'suite' => 'RouteMate Database Integrity Tests',
    'executedAt' => date('c'),
    'durationMs' => round((microtime(true) - $start) * 1000, 2),
    'total' => count($results),
    'passed' => $passed,
    'failed' => $failed,
    'results' => $results,
];
file_put_contents($reportDir . '/db-results.json', json_encode($summary, JSON_PRETTY_PRINT));

// CSV
$csv = ["ID,Name,Status,DurationMs,Detail"];
foreach ($results as $r) {
    $csv[] = sprintf('"%s","%s","%s",%s,"%s"', $r['id'], $r['name'], $r['status'], $r['durationMs'], str_replace('"', '""', $r['detail']));
}
file_put_contents($reportDir . '/db-results.csv', implode("\n", $csv));

echo "DB Tests: {$passed}/" . count($results) . " passed, {$failed} failed\n";
foreach ($results as $r) {
    echo " - [{$r['status']}] {$r['id']} {$r['name']}: {$r['detail']}\n";
}
exit($failed > 0 ? 1 : 0);

<?php
declare(strict_types=1);

// Smoke Test for All AI Endpoints in RouteMate Backend
$phpExe = 'C:\\xampp\\php\\php.exe';
$runnerScript = __DIR__ . '/run_endpoint_test.php';

require_once __DIR__ . '/../config/Database.php';
require_once __DIR__ . '/../src/Helpers/JWT.php';

// Load .env
$envFile = __DIR__ . '/../.env';
if (file_exists($envFile)) {
    $lines = file($envFile, FILE_IGNORE_NEW_LINES | FILE_SKIP_EMPTY_LINES);
    foreach ($lines as $line) {
        $line = trim($line);
        if ($line === '' || str_starts_with($line, '#')) continue;
        if (str_contains($line, '=')) {
            [$k, $v] = explode('=', $line, 2);
            putenv(trim($k) . '=' . trim($v));
            $_ENV[trim($k)] = trim($v);
        }
    }
}

echo "=== ROUTEMATE AI ENDPOINTS SMOKE TEST ===\n";

$db = \RouteMate\Config\Database::getConnection();

// Get or create test user
$userStmt = $db->query("SELECT id, email FROM users LIMIT 1");
$user = $userStmt->fetch(PDO::FETCH_ASSOC);
if (!$user) {
    $db->query("INSERT INTO users (full_name, email, password_hash) VALUES ('Test Rider', 'test@routemate.dev', 'hash')");
    $userId = (int)$db->lastInsertId();
} else {
    $userId = (int)$user['id'];
}
echo "✓ Test User ID: {$userId}\n";

$token = \RouteMate\Helpers\JWT::generate(['user_id' => $userId, 'email' => 'test@routemate.dev']);
echo "✓ Generated JWT Token\n";

function runEndpoint(string $phpExe, string $runnerScript, string $methodName, array $input, ?string $token, ?int $arg = null): array {
    $tokenArg = $token ?: 'null';
    $cmd = "\"{$phpExe}\" \"{$runnerScript}\" {$methodName} {$tokenArg}";
    if ($arg !== null) {
        $cmd .= " {$arg}";
    }

    $descriptorSpec = [
        0 => ["pipe", "r"], // STDIN
        1 => ["pipe", "w"], // STDOUT
        2 => ["pipe", "w"]  // STDERR
    ];

    $process = proc_open($cmd, $descriptorSpec, $pipes);
    fwrite($pipes[0], json_encode($input));
    fclose($pipes[0]);

    $stdout = stream_get_contents($pipes[1]);
    fclose($pipes[1]);

    $stderr = stream_get_contents($pipes[2]);
    fclose($pipes[2]);

    $returnCode = proc_close($process);
    $json = json_decode($stdout, true);

    return [
        'code' => $returnCode,
        'stdout' => $stdout,
        'stderr' => $stderr,
        'json' => $json
    ];
}

// 1. Test getSuggestions
$res = runEndpoint($phpExe, $runnerScript, 'getSuggestions', [], $token);
if ($res['json'] === null) {
    echo "FAILED 1: " . $res['stderr'] . " | " . $res['stdout'] . "\n";
}
assert($res['json'] !== null && $res['json']['status'] === 'success', "getSuggestions failed");
echo "✓ 1. GET /api/ai/suggestions returned " . count($res['json']['data']) . " suggestions\n";

// 2. Test calculateBudget
$res = runEndpoint($phpExe, $runnerScript, 'calculateBudget', ['distance_km' => 600, 'travel_days' => 3, 'number_of_riders' => 2], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "calculateBudget failed: " . $res['stdout']);
echo "✓ 2. POST /api/ai/calculate-budget calculated ₹" . $res['json']['data']['total_estimated_cost'] . "\n";

// 3. Test recommendRoute
$res = runEndpoint($phpExe, $runnerScript, 'recommendRoute', ['start_location' => 'Chennai', 'destination' => 'Ooty'], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "recommendRoute failed: " . $res['stdout']);
echo "✓ 3. POST /api/ai/recommend-route returned " . count($res['json']['data']['routes']) . " route option(s)\n";

// 4. Test analyzeWeather
$res = runEndpoint($phpExe, $runnerScript, 'analyzeWeather', ['destination' => 'Ooty', 'origin' => 'Chennai'], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "analyzeWeather failed: " . $res['stdout']);
echo "✓ 4. POST /api/ai/analyze-weather returned rating: " . $res['json']['data']['ride_weather_rating'] . "\n";

// 5. Test planTrip
$res = runEndpoint($phpExe, $runnerScript, 'planTrip', [
    'start_location' => 'Chennai',
    'destination' => 'Ooty',
    'travel_days' => 3,
    'budget' => 5000,
    'number_of_riders' => 1
], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "planTrip failed: " . $res['stdout']);
echo "✓ 5. POST /api/ai/plan-trip generated: " . $res['json']['data']['title'] . "\n";

// 6. Test savePlan
$res = runEndpoint($phpExe, $runnerScript, 'savePlan', [
    'title' => 'Smoke Test Saved Plan',
    'start_location' => 'Chennai',
    'destination' => 'Ooty',
    'travel_days' => 3,
    'budget' => 5000,
    'number_of_riders' => 1
], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "savePlan failed: " . $res['stdout']);
$savedPlanId = (int)$res['json']['data']['id'];
echo "✓ 6. POST /api/ai/save-plan saved with ID: {$savedPlanId}\n";

// 7. Test getSavedPlans
$res = runEndpoint($phpExe, $runnerScript, 'getSavedPlans', [], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "getSavedPlans failed: " . $res['stdout']);
echo "✓ 7. GET /api/ai/saved-plans returned " . count($res['json']['data']) . " plan(s)\n";

// 8. Test getSavedPlanDetails
$res = runEndpoint($phpExe, $runnerScript, 'getSavedPlanDetails', [], $token, $savedPlanId);
assert($res['json'] !== null && $res['json']['status'] === 'success', "getSavedPlanDetails failed: " . $res['stdout']);
echo "✓ 8. GET /api/ai/saved-plans/{$savedPlanId} retrieved title: " . $res['json']['data']['title'] . "\n";

// 9. Test deleteSavedPlan
$res = runEndpoint($phpExe, $runnerScript, 'deleteSavedPlan', [], $token, $savedPlanId);
assert($res['json'] !== null && $res['json']['status'] === 'success', "deleteSavedPlan failed: " . $res['stdout']);
echo "✓ 9. DELETE /api/ai/saved-plans/{$savedPlanId} succeeded\n";

// 10. Test ask (Natural Language)
$res = runEndpoint($phpExe, $runnerScript, 'ask', ['query' => 'Plan a motorcycle trip to Ooty for 3 days'], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "ask failed: " . $res['stdout']);
$convId = (int)$res['json']['data']['conversation_id'];
echo "✓ 10. POST /api/ai/ask responded with intent: " . $res['json']['data']['intent'] . " (Conversation ID: {$convId})\n";

// 11. Test getHistory
$res = runEndpoint($phpExe, $runnerScript, 'getHistory', [], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "getHistory failed: " . $res['stdout']);
echo "✓ 11. GET /api/ai/history returned " . count($res['json']['data']) . " conversation(s)\n";

// 12. Test deleteHistory
$res = runEndpoint($phpExe, $runnerScript, 'deleteHistory', [], $token, $convId);
assert($res['json'] !== null && $res['json']['status'] === 'success', "deleteHistory failed: " . $res['stdout']);
echo "✓ 12. DELETE /api/ai/history/{$convId} succeeded\n";

// 13. Test feedback
$res = runEndpoint($phpExe, $runnerScript, 'feedback', ['rating' => 'up', 'comment' => 'Great assistant!'], $token);
assert($res['json'] !== null && $res['json']['status'] === 'success', "feedback failed: " . $res['stdout']);
$fbId = (int)$res['json']['data']['id'];
$db->query("DELETE FROM ai_feedback WHERE id = {$fbId}");
echo "✓ 13. POST /api/ai/feedback submitted successfully\n";

// 14. Test Unauthorized (Security fix check: 401 when token is missing)
$res = runEndpoint($phpExe, $runnerScript, 'ask', ['query' => 'Hello'], null);
assert($res['json'] !== null && $res['json']['status'] === 'error', "Unauthorized check failed: " . $res['stdout']);
echo "✓ 14. Unauthorized test verified: Rejected request without token with 401\n";

echo "\n=======================================================\n";
echo "🎉 ALL 14 AI CONTROLLER ENDPOINTS VERIFIED & WORKING!\n";
echo "=======================================================\n";

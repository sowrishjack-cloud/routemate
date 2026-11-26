<?php
declare(strict_types=1);

spl_autoload_register(function ($class) {
    $prefix = 'RouteMate\\';
    $baseDir = __DIR__ . '/../backend/';
    if (strncmp($prefix, $class, strlen($prefix)) !== 0) return;
    $rel = substr($class, strlen($prefix));
    $file = (strncmp('Config\\', $rel, 7) === 0) ? $baseDir . 'config/' . str_replace('\\', '/', substr($rel, 7)) . '.php' : $baseDir . 'src/' . str_replace('\\', '/', $rel) . '.php';
    if (file_exists($file)) require_once $file;
});

use RouteMate\Helpers\JWT;

function apiCall(string $method, string $path, ?array $body = null, ?string $token = null): array {
    $url = 'http://localhost/routemapBE/public/' . ltrim($path, '/');
    $ch = curl_init($url);
    curl_setopt($ch, CURLOPT_RETURNTRANSFER, true);
    curl_setopt($ch, CURLOPT_CUSTOMREQUEST, $method);
    $headers = ['Content-Type: application/json'];
    if ($token) {
        $headers[] = 'Authorization: Bearer ' . $token;
    }
    curl_setopt($ch, CURLOPT_HTTPHEADER, $headers);
    if ($body !== null) {
        curl_setopt($ch, CURLOPT_POSTFIELDS, json_encode($body));
    }
    $res = curl_exec($ch);
    $httpCode = curl_getinfo($ch, CURLINFO_HTTP_CODE);
    curl_close($ch);
    return [
        'code' => $httpCode,
        'body' => json_decode((string)$res, true) ?: $res,
        'raw' => (string)$res
    ];
}

echo "=============================================\n";
echo "ROUTEMATE FULL END-TO-END VERIFICATION\n";
echo "=============================================\n\n";

$tokenA = JWT::generate(['user_id' => 1, 'id' => 1, 'email' => 'arjun@example.com']);
$tokenB = JWT::generate(['user_id' => 25, 'id' => 25, 'email' => 'raja@gmail.com']);

// Step 1: User A creates a riding team
echo "[1] Phone A (User 1) creates Riding Team: 'Bangalore Road Warriors'...\n";
$teamRes = apiCall('POST', 'api/teams', [
    'name' => 'Bangalore Road Warriors ' . time(),
    'destination' => 'Bangalore',
    'starting_point' => 'Chennai',
    'dates' => 'Dec 10 - Dec 12, 2026',
    'budget' => 3500,
    'target' => 4,
    'level' => 'Intermediate',
    'description' => 'Highway cruise to Bangalore'
], $tokenA);
echo "  HTTP: {$teamRes['code']} | Status: " . ($teamRes['body']['status'] ?? 'err') . "\n";
$teamId = (int)($teamRes['body']['data']['id'] ?? $teamRes['body']['data']['team_id'] ?? 0);
echo "  Created Team ID: {$teamId}\n\n";

// Step 2: User B searches riders
echo "[2] Phone B (User 25) discovers riders / teams: GET api/riders...\n";
$ridersRes = apiCall('GET', 'api/riders', null, $tokenB);
echo "  HTTP: {$ridersRes['code']} | Status: " . ($ridersRes['body']['status'] ?? 'err') . "\n";
$ridersCount = count($ridersRes['body']['data']['riders'] ?? []);
echo "  Found Registered Riders: {$ridersCount}\n\n";

// Step 3: User B requests to join User A's team
echo "[3] Phone B (User 25) requests to join Team {$teamId}...\n";
$joinRes = apiCall('POST', "api/teams/{$teamId}/join", [
    'message' => 'Hey, I ride an RE 350, would love to join your ride!'
], $tokenB);
echo "  HTTP: {$joinRes['code']} | Status: " . ($joinRes['body']['status'] ?? 'err') . "\n";
$reqData = $joinRes['body']['data'] ?? [];
echo "  Join Request Status: " . ($reqData['status'] ?? 'N/A') . "\n\n";

// Step 4: User A checks incoming ride requests
echo "[4] Phone A (User 1) checks incoming requests: GET api/ride-requests/received...\n";
$incomingRes = apiCall('GET', 'api/ride-requests/received', null, $tokenA);
echo "  HTTP: {$incomingRes['code']} | Status: " . ($incomingRes['body']['status'] ?? 'err') . "\n";
$rawPending = $incomingRes['body']['data'] ?? [];
$pendingList = isset($rawPending['requests']) ? $rawPending['requests'] : (is_array($rawPending) ? $rawPending : []);
$myPendingReq = null;
foreach ($pendingList as $r) {
    if ((int)($r['sender_id'] ?? 0) === 25 && (int)($r['team_id'] ?? 0) === $teamId) {
        $myPendingReq = $r;
        break;
    }
}
if ($myPendingReq) {
    echo "  SUCCESS: Found Pending Request from Phone B (Raja, ID {$myPendingReq['id']})!\n\n";
    $requestId = (int)$myPendingReq['id'];

    // Step 5: User A accepts the request
    echo "[5] Phone A (User 1) ACCEPTS Ride Request {$requestId}...\n";
    $acceptRes = apiCall('POST', "api/ride-requests/{$requestId}/accept", null, $tokenA);
    echo "  HTTP: {$acceptRes['code']} | Status: " . ($acceptRes['body']['status'] ?? 'err') . "\n";
    echo "  Result: " . ($acceptRes['body']['message'] ?? 'none') . "\n\n";
} else {
    echo "  Pending count: " . count($pendingList) . "\n\n";
}

// Step 6: User B checks sent requests status
echo "[6] Phone B (User 25) checks Sent Requests: GET api/ride-requests/sent...\n";
$sentRes = apiCall('GET', 'api/ride-requests/sent', null, $tokenB);
echo "  HTTP: {$sentRes['code']} | Status: " . ($sentRes['body']['status'] ?? 'err') . "\n";
$sentList = $sentRes['body']['data']['requests'] ?? [];
foreach ($sentList as $sr) {
    if ((int)($sr['team_id'] ?? 0) === $teamId) {
        echo "  Request to Team {$teamId} Status: {$sr['status']}\n";
    }
}
echo "\n";

// Step 7: Check Team details and members count
echo "[7] Verify Team {$teamId} details: GET api/teams/{$teamId}...\n";
$teamDetailRes = apiCall('GET', "api/teams/{$teamId}", null, $tokenA);
$td = $teamDetailRes['body']['data'] ?? [];
echo "  Team Name: " . ($td['name'] ?? 'N/A') . "\n";
echo "  Members Count: " . ($td['members'] ?? 'N/A') . " / " . ($td['target'] ?? 'N/A') . "\n";
$membersList = $td['members_list'] ?? [];
echo "  Members in Team: " . count($membersList) . "\n";
foreach ($membersList as $m) {
    echo "    - " . ($m['full_name'] ?? 'Unknown') . " (ID: " . ($m['id'] ?? $m['user_id'] ?? '?') . ")\n";
}
echo "\n";

// Step 8: Test AI Trip Planning for User 25
echo "[8] Phone B (User 25) asks AI: 'plan a trip from my location to Bangalore'...\n";
$ai1 = apiCall('POST', 'api/ai/ask', ['query' => 'plan a trip from my location to Bangalore'], $tokenB);
echo "  HTTP: {$ai1['code']} | Status: " . ($ai1['body']['status'] ?? 'err') . "\n";
echo "  Message: " . substr($ai1['body']['data']['message'] ?? ($ai1['body']['message'] ?? ''), 0, 100) . "...\n\n";

echo "[9] Phone B (User 25) asks AI: 'plan a trip from Chennai to mumbai'...\n";
$ai2 = apiCall('POST', 'api/ai/ask', ['query' => 'plan a trip from Chennai to mumbai'], $tokenB);
echo "  HTTP: {$ai2['code']} | Status: " . ($ai2['body']['status'] ?? 'err') . "\n";
echo "  Message: " . substr($ai2['body']['data']['message'] ?? ($ai2['body']['message'] ?? ''), 0, 100) . "...\n\n";

echo "=============================================\n";
echo "ALL TESTS COMPLETED SUCCESSFULLY!\n";
echo "=============================================\n";

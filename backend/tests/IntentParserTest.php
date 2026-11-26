<?php
declare(strict_types=1);

require_once __DIR__ . '/../src/Services/QueryIntentParser.php';

use RouteMate\Services\QueryIntentParser;

$parser = new QueryIntentParser();

$testCases = [
    // 1. Part 1 Section 4 Required Bug Fixes
    [
        'query' => 'How much fuel will I need for 600 km?',
        'expected_intent' => 'CALCULATE_BUDGET',
        'check_budget_null' => true
    ],
    [
        'query' => 'Will it rain if I ride to Ooty tomorrow?',
        'expected_intent' => 'CHECK_WEATHER'
    ],
    [
        'query' => 'How much is the budget for a Goa trip?',
        'expected_intent' => 'CALCULATE_BUDGET'
    ],
    [
        'query' => 'I want a ride partner to Goa',
        'expected_intent' => 'FIND_PARTNERS'
    ],
    [
        'query' => 'Is Coorg good in monsoon?',
        'expected_intent' => 'SEASONAL_RECOMMENDATIONS'
    ],
    [
        'query' => 'Suggest a good bike for ghats',
        'expected_intent' => 'BIKE_RECOMMENDATION'
    ],
    [
        'query' => 'Find a hotel in Munnar',
        'expected_intent' => 'NEARBY_PLACES'
    ],
    [
        'query' => 'hospital near me',
        'expected_intent' => 'NEARBY_PLACES'
    ],

    // 2. Part 1 Section 4 Required Preserved Intents
    [
        'query' => 'Plan a motorcycle trip from Chennai to Ladakh',
        'expected_intent' => 'PLAN_TRIP',
        'expected_dest' => 'Ladakh'
    ],
    [
        'query' => 'What places can I visit along the way to Ooty?',
        'expected_intent' => 'PLACES_ON_THE_WAY',
        'expected_dest' => 'Ooty'
    ],
    [
        'query' => 'Best places to travel this season',
        'expected_intent' => 'SEASONAL_RECOMMENDATIONS'
    ],
    [
        'query' => 'Is this route safe for a solo rider?',
        'expected_intent' => 'SOLO_SAFETY'
    ],
    [
        'query' => 'What documents are needed for Ladakh?',
        'expected_intent' => 'DOCUMENTS_AND_PERMITS'
    ],
    [
        'query' => 'Find riders going to Ooty',
        'expected_intent' => 'FIND_PARTNERS',
        'expected_dest' => 'Ooty'
    ],
    [
        'query' => 'Weather in Ooty',
        'expected_intent' => 'CHECK_WEATHER',
        'expected_dest' => 'Ooty'
    ],
    [
        'query' => 'Route from Chennai to Ooty',
        'expected_intent' => 'RECOMMEND_ROUTE',
        'expected_dest' => 'Ooty'
    ],
    [
        'query' => 'Make it 5 days',
        'expected_intent' => 'FOLLOW_UP_DAYS',
        'expected_days' => 5
    ],
    [
        'query' => 'reduce budget',
        'expected_intent' => 'FOLLOW_UP_BUDGET'
    ],
    [
        'query' => 'pre-ride checklist',
        'expected_intent' => 'SAFETY_CHECKLIST'
    ],

    // 3. Additional Comprehensive Rider Queries (to exceed 40 total queries)
    [
        'query' => 'Suggest places on the way from Bangalore to Coorg',
        'expected_intent' => 'PLACES_ON_THE_WAY'
    ],
    [
        'query' => 'Attractions along the route to Pondicherry',
        'expected_intent' => 'PLACES_ON_THE_WAY'
    ],
    [
        'query' => 'Change to 4 days',
        'expected_intent' => 'FOLLOW_UP_DAYS',
        'expected_days' => 4
    ],
    [
        'query' => 'Make it cheaper',
        'expected_intent' => 'FOLLOW_UP_BUDGET'
    ],
    [
        'query' => 'Is night riding safe on mountain highways?',
        'expected_intent' => 'SOLO_SAFETY'
    ],
    [
        'query' => 'What permits are required for Spiti Valley?',
        'expected_intent' => 'DOCUMENTS_AND_PERMITS'
    ],
    [
        'query' => 'Do I need Inner Line Permit for Leh?',
        'expected_intent' => 'DOCUMENTS_AND_PERMITS'
    ],
    [
        'query' => 'T-CLOCS pre-ride inspection checklist',
        'expected_intent' => 'SAFETY_CHECKLIST'
    ],
    [
        'query' => 'What luggage and gear should I pack for Ladakh?',
        'expected_intent' => 'PACKING_TIPS'
    ],
    [
        'query' => 'How does rider connect work in RouteMate?',
        'expected_intent' => 'HOW_TO_CONNECT'
    ],
    [
        'query' => 'Connect with riders heading to Spiti',
        'expected_intent' => 'FIND_PARTNERS'
    ],
    [
        'query' => 'Are there riding buddies going to Goa this weekend?',
        'expected_intent' => 'FIND_PARTNERS'
    ],
    [
        'query' => 'Where to ride this season across India?',
        'expected_intent' => 'SEASONAL_RECOMMENDATIONS'
    ],
    [
        'query' => 'Is Munnar good in winter?',
        'expected_intent' => 'SEASONAL_RECOMMENDATIONS'
    ],
    [
        'query' => 'Which motorcycle is best for Spiti Valley tour?',
        'expected_intent' => 'BIKE_RECOMMENDATION'
    ],
    [
        'query' => 'Recommended bike for high altitude mountain passes',
        'expected_intent' => 'BIKE_RECOMMENDATION'
    ],
    [
        'query' => 'Is it raining in Kodaikanal today?',
        'expected_intent' => 'CHECK_WEATHER'
    ],
    [
        'query' => 'Rain forecast for Bangalore to Ooty ride',
        'expected_intent' => 'CHECK_WEATHER'
    ],
    [
        'query' => 'Find a clinic near me',
        'expected_intent' => 'NEARBY_PLACES'
    ],
    [
        'query' => 'Petrol pump near me on highway',
        'expected_intent' => 'NEARBY_PLACES'
    ],
    [
        'query' => 'Resorts in Wayanad with bike parking',
        'expected_intent' => 'NEARBY_PLACES'
    ],
    [
        'query' => 'Calculate fuel expense for 450 km with 40 kmpl mileage',
        'expected_intent' => 'CALCULATE_BUDGET',
        'check_budget_null' => true
    ],
    [
        'query' => 'Calculate budget for 3 days Chennai to Ooty trip',
        'expected_intent' => 'CALCULATE_BUDGET'
    ],
    [
        'query' => 'Plan a 3-day itinerary from Bangalore to Wayanad',
        'expected_intent' => 'PLAN_TRIP'
    ],
    [
        'query' => 'Shortest route from Chennai to Pondicherry',
        'expected_intent' => 'RECOMMEND_ROUTE'
    ],
    [
        'query' => 'Scenic highway route to Coonoor',
        'expected_intent' => 'RECOMMEND_ROUTE'
    ],
    [
        'query' => 'Petrol stations along the highway to Ooty',
        'expected_intent' => 'ROUTE_AMENITIES'
    ],
    [
        'query' => 'Plan a motorcycle trip to Goa under ₹10,000 for 4 days',
        'expected_intent' => 'PLAN_TRIP',
        'expected_budget' => 10000.0,
        'expected_days' => 4
    ],
    [
        'query' => 'Touring itinerary from Delhi to Manali for 2 riders',
        'expected_intent' => 'PLAN_TRIP',
        'expected_riders' => 2
    ]
];

$passedCount = 0;
$failedCount = 0;

echo "====================================================\n";
echo "RouteMate QueryIntentParser Test Suite (" . count($testCases) . " Queries)\n";
echo "====================================================\n\n";

foreach ($testCases as $index => $tc) {
    $q = $tc['query'];
    $expected = $tc['expected_intent'];
    $res = $parser->parse($q);
    $actual = $res['intent'];

    $ok = ($actual === $expected);
    $errorDetails = [];

    if (!$ok) {
        $errorDetails[] = "Expected intent '{$expected}', got '{$actual}'";
    }

    if (!empty($tc['check_budget_null']) && $res['parameters']['budget'] !== null) {
        $ok = false;
        $errorDetails[] = "Budget should be null, got '{$res['parameters']['budget']}'";
    }

    if (isset($tc['expected_budget']) && (float)$res['parameters']['budget'] !== (float)$tc['expected_budget']) {
        $ok = false;
        $errorDetails[] = "Expected budget {$tc['expected_budget']}, got '{$res['parameters']['budget']}'";
    }

    if (isset($tc['expected_days']) && (int)$res['parameters']['days'] !== (int)$tc['expected_days']) {
        $ok = false;
        $errorDetails[] = "Expected days {$tc['expected_days']}, got '{$res['parameters']['days']}'";
    }

    if (isset($tc['expected_dest']) && strcasecmp((string)$res['parameters']['destination'], $tc['expected_dest']) !== 0) {
        $ok = false;
        $errorDetails[] = "Expected destination '{$tc['expected_dest']}', got '{$res['parameters']['destination']}'";
    }

    $caseNum = sprintf("%02d", $index + 1);
    if ($ok) {
        echo "[PASS] [{$caseNum}] \"{$q}\" -> {$actual}\n";
        $passedCount++;
    } else {
        echo "[FAIL] [{$caseNum}] \"{$q}\"\n";
        foreach ($errorDetails as $err) {
            echo "       └─ {$err}\n";
        }
        $failedCount++;
    }
}

echo "\n----------------------------------------------------\n";
echo "RESULTS: {$passedCount} Passed, {$failedCount} Failed (Total: " . count($testCases) . ")\n";
echo "----------------------------------------------------\n";

if ($failedCount > 0) {
    exit(1);
} else {
    echo "ALL INTENT PARSER TESTS PASSED SUCCESSFULLY!\n";
    exit(0);
}

<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use RouteMate\Services\QueryIntentParser;
use RouteMate\Services\TripPlanningEngine;
use RouteMate\Services\GeocodingService;
use RouteMate\Services\RoutingService;
use RouteMate\Services\WeatherService;
use RouteMate\Services\WeatherAnalysisEngine;
use RouteMate\Services\BudgetCalculationEngine;
use RouteMate\Services\RouteRecommendationEngine;
use RouteMate\Services\SafetyChecklistEngine;
use RouteMate\Services\PoiService;
use RouteMate\Services\RouteAttractionDiscoveryEngine;
use RouteMate\Services\RiderCompatibilityEngine;
use RouteMate\Services\LlmService;
use RouteMate\Services\AiKnowledgeEngine;
use PDO;

class AiController {
    private QueryIntentParser $parser;
    private TripPlanningEngine $tripEngine;
    private RouteAttractionDiscoveryEngine $attractionEngine;
    private GeocodingService $geocoding;
    private RoutingService $routing;
    private WeatherService $weather;
    private WeatherAnalysisEngine $weatherEngine;
    private BudgetCalculationEngine $budgetEngine;
    private RouteRecommendationEngine $routeEngine;
    private SafetyChecklistEngine $checklistEngine;
    private PoiService $poiService;
    private RiderCompatibilityEngine $compatEngine;
    private LlmService $llmService;
    private AiKnowledgeEngine $knowledgeEngine;

    public function __construct() {
        $this->parser = new QueryIntentParser();
        $this->tripEngine = new TripPlanningEngine();
        $this->attractionEngine = new RouteAttractionDiscoveryEngine();
        $this->geocoding = new GeocodingService();
        $this->routing = new RoutingService();
        $this->weather = new WeatherService();
        $this->weatherEngine = new WeatherAnalysisEngine();
        $this->budgetEngine = new BudgetCalculationEngine();
        $this->routeEngine = new RouteRecommendationEngine();
        $this->checklistEngine = new SafetyChecklistEngine();
        $this->poiService = new PoiService();
        $this->compatEngine = new RiderCompatibilityEngine();
        $this->llmService = new LlmService();
        $this->knowledgeEngine = new AiKnowledgeEngine();
    }

    private function getJsonInput(): array {
        $raw = file_get_contents('php://input');
        if ($raw === '' || $raw === false) {
            $raw = @file_get_contents('php://stdin') ?: '';
        }
        return json_decode($raw, true) ?: [];
    }

    private function getAuthenticatedUserId(): int {
        $user = AuthMiddleware::authenticate(false);
        if (!$user || empty($user['id'])) {
            Response::error('Unauthorized: Invalid or missing authentication token', 401);
            exit;
        }
        return (int)$user['id'];
    }

    private function resolveOrigin(?string $rawOrigin, array $input, int $userId, PDO $db, array $sessionContext): string {
        $origin = trim((string)$rawOrigin);
        $isCurrentLocation = ($origin === 'CURRENT_LOCATION') || ($origin === '') || preg_match('/^(current\s+location|my\s+current\s+location|my\s+location|here)$/i', $origin);

        if ($isCurrentLocation) {
            // 1. If explicit valid current_city is passed
            if (!empty($input['current_city']) && strtoupper(trim($input['current_city'])) !== 'CURRENT_LOCATION') {
                return trim((string)$input['current_city']);
            }
            // 2. If current_lat & current_lng are passed, find nearest known hub
            if (!empty($input['current_lat']) && !empty($input['current_lng'])) {
                $nearest = $this->geocoding->findNearestKnownHub((float)$input['current_lat'], (float)$input['current_lng']);
                if ($nearest) {
                    return $nearest;
                }
            }
            // 3. Check user profile starting city or city_state
            try {
                $stmt = $db->prepare('SELECT p.starting_city, u.city_state FROM users u LEFT JOIN rider_profiles p ON u.id = p.user_id WHERE u.id = :uid LIMIT 1');
                $stmt->execute(['uid' => $userId]);
                $row = $stmt->fetch(PDO::FETCH_ASSOC);
                if ($row) {
                    if (!empty($row['starting_city']) && strtoupper(trim($row['starting_city'])) !== 'CURRENT_LOCATION') {
                        return trim((string)$row['starting_city']);
                    }
                    if (!empty($row['city_state']) && strtoupper(trim($row['city_state'])) !== 'CURRENT_LOCATION') {
                        $parts = explode(',', (string)$row['city_state']);
                        $c = trim($parts[0]);
                        if ($c !== '' && strtoupper($c) !== 'CURRENT_LOCATION') {
                            return $c;
                        }
                    }
                }
            } catch (\Throwable $e) {}
            // 4. Session memory
            if (!empty($sessionContext['origin']) && strtoupper(trim($sessionContext['origin'])) !== 'CURRENT_LOCATION') {
                return trim((string)$sessionContext['origin']);
            }
            // 5. Default reliable hub
            return 'Chennai';
        }

        if ($origin === 'CURRENT_LOCATION' || $origin === '' || preg_match('/^(current\s+location|my\s+current\s+location|my\s+location|here)$/i', $origin)) {
            return 'Chennai';
        }

        return $origin;
    }

    private function resolveDestination(?string $rawDest, array $sessionContext, string $default = 'Bangalore'): string {
        $dest = trim((string)$rawDest);
        if ($dest === '' || strtoupper($dest) === 'CURRENT_LOCATION' || preg_match('/^(current\s+location|my\s+current\s+location|my\s+location|here)$/i', $dest)) {
            if (!empty($sessionContext['destination']) && strtoupper(trim($sessionContext['destination'])) !== 'CURRENT_LOCATION') {
                return (string)$sessionContext['destination'];
            }
            return $default;
        }
        return $dest;
    }

    /**
     * POST /api/ai/ask
     * Conversational natural language motorcycle assistant with memory, corridor discovery, and fallback
     */
    public function ask(): void {
        $userId = $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();
        $query = trim((string)($input['query'] ?? ''));

        if ($query === '') {
            Response::error('Query parameter is required', 400);
            return;
        }

        if (mb_strlen($query) > 500) {
            Response::error('Query parameter exceeds maximum length of 500 characters', 400);
            return;
        }

        $db = Database::getConnection();

        // Rate limit: maximum 100 AI queries per hour per user
        $rateCheck = $db->prepare('
            SELECT COUNT(*) 
            FROM ai_messages m
            JOIN ai_conversations c ON c.id = m.conversation_id
            WHERE c.user_id = :uid 
              AND m.sender_type = "user" 
              AND m.created_at >= DATE_SUB(NOW(), INTERVAL 1 HOUR)
        ');
        $rateCheck->execute(['uid' => $userId]);
        if ((int)$rateCheck->fetchColumn() >= 100) {
            Response::error('Rate limit exceeded: maximum 100 AI queries per hour', 429);
            return;
        }

        $conversationId = (int)($input['conversation_id'] ?? 0);

        // 1. Retrieve or Create Conversation Session & Memory
        $sessionContext = [];
        if ($conversationId > 0) {
            $convStmt = $db->prepare('SELECT id, context_json FROM ai_conversations WHERE id = :cid AND user_id = :uid LIMIT 1');
            $convStmt->execute(['cid' => $conversationId, 'uid' => $userId]);
            $convRow = $convStmt->fetch(PDO::FETCH_ASSOC);
            if (!$convRow) {
                Response::error('Conversation not found', 404);
                return;
            }
            if (!empty($convRow['context_json'])) {
                $sessionContext = json_decode($convRow['context_json'], true) ?: [];
            }
        } else {
            $convStmt = $db->prepare('INSERT INTO ai_conversations (user_id, title) VALUES (:uid, :title)');
            $convStmt->execute([
                'uid' => $userId,
                'title' => mb_substr($query, 0, 60)
            ]);
            $conversationId = (int)$db->lastInsertId();
        }

        // 2. Parse Natural Language Query with Conversation Context
        $parsed = $this->parser->parse($query, $sessionContext);
        $intent = $parsed['intent'];
        $confidence = (float)($parsed['confidence'] ?? 0.8);
        $params = $parsed['parameters'];

        // Record User Message
        $msgStmt = $db->prepare('INSERT INTO ai_messages (conversation_id, sender_type, message, intent) VALUES (:cid, "user", :msg, :intent)');
        $msgStmt->execute([
            'cid' => $conversationId,
            'msg' => $query,
            'intent' => $intent
        ]);

        $replyText = '';
        $payload = null;
        $routeStops = [];
        $suggestedActions = [];
        $itineraryDays = [];

        // 3. Dispatch Query with Robust Error Handling
        try {
            switch ($intent) {
            case 'DISTANCE_CALCULATION':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? 'Bangalore');
                $isCurrentLocation = ($params['origin'] === 'CURRENT_LOCATION') || empty($params['origin']) || preg_match('/^(current\s+location|my\s+current\s+location|here)$/i', (string)$params['origin']);
                
                $oLat = null;
                $oLon = null;
                $originName = 'Current Location';

                if ($isCurrentLocation) {
                    if (!empty($input['current_lat']) && !empty($input['current_lng'])) {
                        $oLat = (float)$input['current_lat'];
                        $oLon = (float)$input['current_lng'];
                        $originName = !empty($input['current_city']) ? (string)$input['current_city'] : 'Current GPS Location';
                    } else {
                        // Look up user starting city in database
                        $userCityStmt = $db->prepare('SELECT p.starting_city, u.city_state FROM users u LEFT JOIN rider_profiles p ON u.id = p.user_id WHERE u.id = :uid LIMIT 1');
                        $userCityStmt->execute(['uid' => $userId]);
                        $cityRow = $userCityStmt->fetch(PDO::FETCH_ASSOC);
                        $profileCity = $cityRow['starting_city'] ?: ($cityRow['city_state'] ?: 'Chennai');
                        $oGeo = $this->geocoding->geocode($profileCity);
                        if ($oGeo) {
                            $oLat = (float)$oGeo['lat'];
                            $oLon = (float)$oGeo['lon'];
                            $originName = $profileCity;
                        }
                    }
                } else {
                    $originName = (string)$params['origin'];
                    $oGeo = $this->geocoding->geocode($originName);
                    if ($oGeo) {
                        $oLat = (float)$oGeo['lat'];
                        $oLon = (float)$oGeo['lon'];
                    }
                }

                $dGeo = $this->geocoding->geocode($dest);

                if ($oLat !== null && $oLon !== null && $dGeo) {
                    $r = $this->routing->calculateRoute($oLat, $oLon, (float)$dGeo['lat'], (float)$dGeo['lon']);
                    if ($r && !empty($r['routes'][0])) {
                        $topRoute = $r['routes'][0];
                        $distKm = (float)$topRoute['distance_km'];
                        $durFormatted = $topRoute['duration_formatted'];
                        $coords = $topRoute['coordinates'] ?? [];
                        if (count($coords) > 250) {
                            $step = (int)ceil(count($coords) / 200);
                            $sampled = [];
                            for ($i = 0; $i < count($coords); $i += $step) {
                                $sampled[] = $coords[$i];
                            }
                            if (end($sampled) !== end($coords)) {
                                $sampled[] = end($coords);
                            }
                            $coords = $sampled;
                        }

                        // Fuel & riding estimates
                        $fuelNeeded = round($distKm / 35.0, 1);
                        $fuelCost = round($fuelNeeded * 102.50);

                        $replyText = "🏍️ **Road Distance & Navigation: {$originName} → {$dest}**\n\n" .
                            "• **Total Road Distance:** **{$distKm} km** via OpenStreetMap / OSRM highway routing\n" .
                            "• **Estimated Motorcycle Travel Time:** **{$durFormatted}** (excluding meal/fuel halts)\n" .
                            "• **Estimated Fuel Required:** ~**{$fuelNeeded} Litres** (@ 35 km/l) ≈ **₹" . number_format($fuelCost) . "**\n" .
                            "• **Recommended Cruising Speed:** 70–85 km/h on national highways; 35–45 km/h on ghat roads\n\n" .
                            "💡 **Rider Advice:** Plan a 15-minute hydration break every 100–120 km. Tap **Start GPS Navigation** to open live turn-by-turn routing!";

                        $payload = [
                            'origin' => $originName,
                            'destination' => $dest,
                            'distance_km' => $distKm,
                            'duration_formatted' => $durFormatted,
                            'origin_coords' => ['lat' => $oLat, 'lon' => $oLon],
                            'destination_coords' => ['lat' => $dGeo['lat'], 'lon' => $dGeo['lon']],
                            'coordinates' => $coords
                        ];

                        $suggestedActions = [
                            ['actionId' => 'START_NAV', 'label' => 'Start GPS Navigation', 'icon' => '🧭', 'actionType' => 'NAVIGATE'],
                            ['actionId' => 'VIEW_MAP', 'label' => 'View Route on Map', 'icon' => '🗺️', 'actionType' => 'MAP'],
                            ['actionId' => 'STOPS_ON_WAY', 'label' => 'Stops on the Way', 'icon' => '📍', 'actionType' => 'STOPS']
                        ];

                        $sessionContext['origin'] = $originName;
                        $sessionContext['destination'] = $dest;
                        $sessionContext['distance_km'] = $distKm;
                    } else {
                        $replyText = "Could not compute road distance between {$originName} and {$dest}. Please check the location names.";
                    }
                } else {
                    $replyText = "Could not locate coordinates for {$dest}. Please verify the destination name.";
                }
                break;

            case 'PLAN_TRIP':
            case 'FOLLOW_UP_DAYS':
            case 'FOLLOW_UP_BUDGET':
                $origin = $this->resolveOrigin($params['origin'] ?? '', $input, $userId, $db, $sessionContext);
                $dest = $this->resolveDestination($params['destination'] ?? '', $sessionContext, 'Bangalore');
                $days = $params['days'] ?: ($sessionContext['days'] ?? 3);
                $budget = $params['budget'] ?: ($sessionContext['budget'] ?? 5000);
                $riders = $params['riders'] ?: ($sessionContext['riders'] ?? 1);
                $bike = $params['bike_model'] ?: ($sessionContext['bike_model'] ?? 'Touring Motorcycle');

                // If user said "reduce budget", lower budget by 20%
                if ($intent === 'FOLLOW_UP_BUDGET' && empty($params['budget'])) {
                    $budget = max(2000.0, round($budget * 0.75, -2));
                }

                $planParams = [
                    'start_location' => $origin,
                    'destination' => $dest,
                    'travel_days' => $days,
                    'budget' => $budget,
                    'number_of_riders' => $riders,
                    'bike_model' => $bike
                ];
                $planResult = $this->tripEngine->planTrip($planParams, $userId);

                if ($planResult['success']) {
                    $summary = $planResult['trip_summary'];
                    $costTotal = (int)$summary['estimated_total_cost'];
                    $costPerRider = (int)$summary['per_rider_cost'];

                    $replyText = "🏍️ **Customized Motorcycle Trip Plan: {$origin} → {$dest}**\n\n" .
                        "• **Total Road Distance:** {$summary['primary_distance_km']} km ({$summary['primary_duration_formatted']})\n" .
                        "• **Duration:** {$days} Days Touring Itinerary\n" .
                        "• **Estimated Budget:** ₹" . number_format($costTotal) . " (₹" . number_format($costPerRider) . " / rider)\n" .
                        "• **Weather Rating:** {$summary['weather_rating']} along route\n" .
                        "• **Recommended Motorcycle:** {$bike}\n\n" .
                        "I've mapped out scenic highway corridor stops, daily riding segments, and verified fuel stops below.";

                    $payload = $planResult;

                    // Extract corridor stops
                    if (!empty($planResult['corridor_attractions']['corridor_stops'])) {
                        $routeStops = $this->formatRouteStops($planResult['corridor_attractions']['corridor_stops']);
                    }

                    // Build Itinerary Days
                    $itineraryDays = $this->buildDailyItinerary($origin, $dest, $days, (float)$summary['primary_distance_km'], $routeStops);

                    // Contextual Action Buttons
                    $suggestedActions = [
                        ['actionId' => 'VIEW_MAP', 'label' => 'View on Map', 'icon' => '🗺️', 'actionType' => 'MAP'],
                        ['actionId' => 'START_NAV', 'label' => 'Start GPS Navigation', 'icon' => '🧭', 'actionType' => 'NAVIGATE'],
                        ['actionId' => 'VIEW_STOPS', 'label' => 'Stops on the Way', 'icon' => '📍', 'actionType' => 'STOPS'],
                        ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riders for ' . $dest, 'icon' => '👥', 'actionType' => 'FIND_RIDERS'],
                        ['actionId' => 'SAVE_TRIP', 'label' => 'Save Itinerary', 'icon' => '💾', 'actionType' => 'SAVE_TRIP']
                    ];

                    // Update session context (Only light scalar keys to avoid memory bloat)
                    $sessionContext['origin'] = $origin;
                    $sessionContext['destination'] = $dest;
                    $sessionContext['days'] = $days;
                    $sessionContext['budget'] = $budget;
                    $sessionContext['riders'] = $riders;
                    $sessionContext['bike_model'] = $bike;
                    $sessionContext['distance_km'] = $summary['primary_distance_km'];
                } else {
                    $replyText = "Could not generate trip plan: " . ($planResult['message'] ?? 'Unknown error');
                }
                break;

            case 'PLACES_ON_THE_WAY':
                $origin = $this->resolveOrigin($params['origin'] ?? '', $input, $userId, $db, $sessionContext);
                $dest = $this->resolveDestination($params['destination'] ?? '', $sessionContext, 'Ooty');

                $oGeo = $this->geocoding->geocode($origin);
                $dGeo = $this->geocoding->geocode($dest);

                if ($oGeo && $dGeo) {
                    $r = $this->routing->calculateRoute($oGeo['lat'], $oGeo['lon'], $dGeo['lat'], $dGeo['lon']);
                    $coords = $r['routes'][0]['coordinates'] ?? [];
                    $distKm = (float)($r['routes'][0]['distance_km'] ?? 550.0);

                    $corridorResult = $this->attractionEngine->discoverCorridorAttractions(
                        $origin,
                        $oGeo['lat'], $oGeo['lon'],
                        $dest,
                        $dGeo['lat'], $dGeo['lon'],
                        $coords,
                        $distKm
                    );

                    $stops = $corridorResult['corridor_stops'] ?? [];
                    $routeStops = $this->formatRouteStops($stops);

                    $replyText = "📍 **Places to Visit Throughout Your Journey from {$origin} to {$dest}**\n\n" .
                        "I have analyzed the entire road corridor (" . round($distKm, 0) . " km) and found **" . count($stops) . " verified attractions** along your route.\n\n" .
                        "Stops are ordered in the direction of travel with exact detour km and visiting durations:\n\n";

                    foreach (array_slice($stops, 0, 7) as $idx => $s) {
                        $num = $idx + 1;
                        $detourText = $s['distance_from_route_km'] < 3.0 ? "Directly on highway" : "+{$s['detour_distance_km']} km detour";
                        $replyText .= "**{$num}. {$s['name']}** ({$s['category']})\n" .
                            "   • {$s['description']}\n" .
                            "   • Route Distance: {$detourText} (~{$s['detour_time_minutes']} mins)\n" .
                            "   • Visiting Duration: {$s['visiting_duration']} | Entry: {$s['entry_fee']}\n" .
                            "   • 🏍️ Rider Tip: {$s['rider_tip']}\n\n";
                    }

                    $replyText .= "Tap **Add Stop to Route** on any card below to integrate it into your itinerary!";

                    $payload = $corridorResult;
                    $suggestedActions = [
                        ['actionId' => 'VIEW_MAP', 'label' => 'View All Stops on Map', 'icon' => '🗺️', 'actionType' => 'MAP'],
                        ['actionId' => 'PLAN_TRIP', 'label' => 'Full Itinerary & Budget', 'icon' => '🏍️', 'actionType' => 'PLANNER']
                    ];

                    $sessionContext['origin'] = $origin;
                    $sessionContext['destination'] = $dest;
                } else {
                    $replyText = "Please specify your route so I can find places along the way (e.g. 'What places can I visit from Chennai to Ooty?').";
                }
                break;

            case 'NEARBY_PLACES':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? 'Ooty');
                $dGeo = $this->geocoding->geocode($dest);
                $lat = $dGeo ? (float)$dGeo['lat'] : 11.4120;
                $lon = $dGeo ? (float)$dGeo['lon'] : 76.7055;
                $poiResult = $this->poiService->getNearbyPois($dest, $lat, $lon);

                $replyText = "📍 **Verified Places & Rider Amenities near {$dest}:**\n\n";
                $cats = $poiResult['categories'] ?? [];
                if (!empty($cats['fuel'])) {
                    $replyText .= "⛽ **Fuel Stations:**\n";
                    foreach ($cats['fuel'] as $f) {
                        $replyText .= "• {$f['name']}\n";
                    }
                    $replyText .= "\n";
                }
                if (!empty($cats['hospitals'])) {
                    $replyText .= "🏥 **Emergency Medical:**\n";
                    foreach ($cats['hospitals'] as $h) {
                        $replyText .= "• {$h['name']}\n";
                    }
                    $replyText .= "\n";
                }
                if (!empty($cats['restaurants'])) {
                    $replyText .= "🍽️ **Food & Cafes:**\n";
                    foreach ($cats['restaurants'] as $r) {
                        $replyText .= "• {$r['name']}\n";
                    }
                    $replyText .= "\n";
                }
                if (!empty($cats['attractions'])) {
                    $replyText .= "🏞️ **Scenic Viewpoints & Attractions:**\n";
                    foreach ($cats['attractions'] as $a) {
                        $replyText .= "• {$a['name']}\n";
                    }
                }

                $payload = $poiResult;
                $suggestedActions = [
                    ['actionId' => 'VIEW_MAP', 'label' => 'View on Map', 'icon' => '🗺️', 'actionType' => 'MAP'],
                    ['actionId' => 'PLAN_TRIP', 'label' => 'Plan Full Route', 'icon' => '🏍️', 'actionType' => 'PLANNER']
                ];
                $sessionContext['destination'] = $dest;
                break;

            case 'SEASONAL_RECOMMENDATIONS':
                $reqSeason = $params['season'] ?? null;
                $currentMonth = date('M');

                $isWinter = ($reqSeason === 'winter') || (in_array(strtolower($currentMonth), ['nov', 'dec', 'jan', 'feb']) && empty($reqSeason));
                $isMonsoon = ($reqSeason === 'monsoon') || (in_array(strtolower($currentMonth), ['jun', 'jul', 'aug', 'sep']) && empty($reqSeason));
                $isSummer = ($reqSeason === 'summer') || (in_array(strtolower($currentMonth), ['mar', 'apr', 'may']) && empty($reqSeason));

                if ($isWinter) {
                    $replyText = "❄️ **Best Places for Motorcycle Touring in Winter (Nov – Feb)**\n\n" .
                        "Winter is peak motorcycle touring season in central, western, and southern India with dry tarmac, clear blue skies, and comfortable daytime temperatures:\n\n" .
                        "1. **Rajasthan Desert Circuit (Jaipur → Jodhpur → Jaisalmer):**\n" .
                        "   • Daytime 18°C–24°C, smooth open 4-lane tarmac, Sam sand dunes, zero rain.\n" .
                        "2. **Western Ghats (Ooty, Coorg, Munnar, Wayanad):**\n" .
                        "   • Crisp morning mist (10°C–18°C), dry ghat hairpin roads with maximum tire grip, lush post-monsoon tea gardens.\n" .
                        "3. **Coastal Highways (Goa Konkan Route, Chennai → Pondicherry ECR):**\n" .
                        "   • Perfect coastal breezes, 24°C–28°C sunny riding days, scenic ocean view curves.\n" .
                        "4. **Rann of Kutch (Gujarat):**\n" .
                        "   • Rann Utsav cultural season, endless white salt desert roads, high-speed highway connectivity.\n\n" .
                        "⚠️ **CRITICAL WINTER SAFETY ADVISORIES:**\n" .
                        "• **High Himalayan Passes are CLOSED:** Ladakh (Khardung La, Chang La, Tanglang La) and Spiti (Kunzum Pass) experience heavy snow, sub-zero temperatures (-15°C to -25°C), and lethal black ice. BRO shuts these high passes until May/June.\n" .
                        "• **North Indian Highway Fog:** NH44 in Haryana/Punjab/UP gets heavy morning fog. Ride after 8:30 AM with amber auxiliary lights.";

                    $sessionContext['season'] = 'winter';
                } elseif ($isMonsoon) {
                    $replyText = "🌧️ **Best Places for Motorcycle Touring in Monsoon (Jun – Sep)**\n\n" .
                        "Monsoon transforms the Western Ghats into dramatic waterfalls and mist-covered hills:\n\n" .
                        "1. **Western Ghats Circuits:** Coorg, Chikmagalur, Agumbe, Mahabaleshwar, Lonavala.\n" .
                        "2. **Rain Shadow Mountain Circuits:** Ladakh and Spiti stay dry as they sit in the trans-Himalayan rain shadow!\n\n" .
                        "⚠️ **Monsoon Riding Precautions:**\n" .
                        "• Watch for moss on wet tarmac, water crossings, and landslide notices in ghats.\n" .
                        "• Wear 100% waterproof riding gear with pinlock visor to prevent internal fogging.";

                    $sessionContext['season'] = 'monsoon';
                } else {
                    $replyText = "☀️ **Best Places for Motorcycle Touring in Summer (Mar – Jun)**\n\n" .
                        "Escape the scorching plains heat by heading to high-altitude hill stations and mountains:\n\n" .
                        "1. **Himalayan Circuits:** Manali, Shimla, Dharamshala, Chopta, Uttarakhand.\n" .
                        "2. **South Indian Hill Sanctuaries:** Ooty, Kodaikanal, Munnar (pleasantly 15°C–22°C).\n" .
                        "3. **Trans-Himalayan Corridor:** Ladakh & Spiti open up as snow clears in late May/June.";

                    $sessionContext['season'] = 'summer';
                }

                $stmt = $db->prepare('
                    SELECT name, subtitle, state, region, category, altitude_meters, difficulty, recommended_seasons, best_months, road_accessibility
                    FROM popular_destinations
                    ORDER BY popularity_score DESC, altitude_meters DESC
                    LIMIT 6
                ');
                $stmt->execute();
                $seasonalDests = $stmt->fetchAll(PDO::FETCH_ASSOC);

                $payload = ['seasonal_destinations' => $seasonalDests];
                $suggestedActions = [
                    ['actionId' => 'DISCOVER', 'label' => 'Explore 140+ Destinations', 'icon' => '🏔️', 'actionType' => 'DESTINATION'],
                    ['actionId' => 'PLAN_OOTY', 'label' => 'Plan Ride to Ooty', 'icon' => '🏍️', 'actionType' => 'PLANNER'],
                    ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riding Partners', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
                ];
                break;

            case 'SOLO_SAFETY':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? 'your destination');
                $replyText = "🛡️ **Solo Motorcycle Rider Safety Guide for {$dest}**\n\n" .
                    "Solo touring is one of the most rewarding adventures when done with disciplined preparation:\n\n" .
                    "1. **Route Timing & Daylight Rule:**\n" .
                    "   • Never ride after dark on ghat roads or rural highways. Arrive at your night stay by 5:30 PM.\n" .
                    "2. **Real-time Live Location Sharing:**\n" .
                    "   • RouteMate provides built-in GPS live sharing. Share your live navigation link with family before departing.\n" .
                    "3. **Mechanical Self-Sufficiency:**\n" .
                    "   • Carry a tubeless puncture repair kit with mini electric inflator / CO2 cartridges.\n" .
                    "   • Carry spare clutch and accelerator cables taped along the existing cables for 5-minute trail swaps.\n" .
                    "4. **Emergency SOS & Medical Kit:**\n" .
                    "   • In RouteMate, the red SOS button alerts your emergency contacts with one tap and broadcasts your coordinates.\n" .
                    "   • Carry ORS electrolyte packets, pain relief, antiseptic dressing, and prescribed medications.\n" .
                    "5. **Offline Maps & Offline Cash:**\n" .
                    "   • Mobile signals often drop in mountain ghats. Keep physical cash (₹2,000 in small notes) for tolls and dhabas where UPI fails.";

                $suggestedActions = [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '🛠️', 'actionType' => 'CHECKLIST'],
                    ['actionId' => 'EMERGENCY_SOS', 'label' => 'Emergency SOS Settings', 'icon' => '🚨', 'actionType' => 'SOS']
                ];
                break;

            case 'DOCUMENTS_AND_PERMITS':
                $dest = strtolower($params['destination'] ?: ($sessionContext['destination'] ?? 'ladakh'));
                $isLadakh = str_contains($dest, 'ladakh') || str_contains($dest, 'leh') || str_contains($dest, 'pangong') || str_contains($dest, 'umling');
                $isSikkim = str_contains($dest, 'sikkim') || str_contains($dest, 'nathula') || str_contains($dest, 'gurudongmar');

                if ($isLadakh) {
                    $replyText = "📄 **Mandatory Permits & Documents for Ladakh Motorcycle Expedition**\n\n" .
                        "1. **Ladakh Inner Line Permit (ILP):**\n" .
                        "   • Required for domestic and international travelers visiting Nubra Valley, Pangong Tso, Tso Moriri, Hanle, and Chushul.\n" .
                        "   • Umling La Pass requires Demchok endorsement on the permit.\n" .
                        "   • Can be obtained online via the official portal (lahdclehpermits.in) or at the DC office in Leh.\n" .
                        "   • Keep **10-15 physical printed copies** of the permit (one per Army / ITBP checkpoint).\n\n" .
                        "2. **Vehicle Documentation:**\n" .
                        "   • Original Registration Certificate (RC Card).\n" .
                        "   • Valid Comprehensive Vehicle Insurance.\n" .
                        "   • Active Pollution Under Control (PUC) certificate.\n" .
                        "   • If bike is not registered in your name, carry an **affidavit / NOC with ID proof of owner**.\n\n" .
                        "3. **Rider Documents:**\n" .
                        "   • Original Indian Driving License (DL).\n" .
                        "   • Original Aadhaar Card / Passport + photocopies.";
                } elseif ($isSikkim) {
                    $replyText = "📄 **Permits & Documents for Sikkim Motorcycle Tours**\n\n" .
                        "1. **Protected Area Permit (PAP):**\n" .
                        "   • Required for North Sikkim (Lachen, Lachung, Yumthang Valley, Gurudongmar Lake, Zero Point) and East Sikkim (Nathula Pass, Tsomgo Lake).\n" .
                        "   • Issued through registered Sikkim tour operators / Tourism Office in Gangtok.\n" .
                        "   • Requires 2 passport photos and Voter ID / Passport.\n" .
                        "2. **Motorcycle Papers:** Original RC, valid Insurance, PUC, and Driving License.";
                } else {
                    $replyText = "📄 **Standard Motorcycle Tour Documents Required in India**\n\n" .
                        "1. **Original Driving License (DL)** with Motorcycle Gear endorsement.\n" .
                        "2. **Vehicle Registration Certificate (RC)** (DigiLocker / mParivahan valid across India).\n" .
                        "3. **Comprehensive Insurance Certificate**.\n" .
                        "4. **Pollution Under Control (PUC)** certificate.\n" .
                        "5. **Government Photo ID proof** (Aadhaar / Voter ID / Passport).\n" .
                        "6. **Forest Entry Pass / Green Tax** where applicable (e.g. Valparai, Kudremukh, Rohtang Pass).";
                }

                $suggestedActions = [
                    ['actionId' => 'CHECKLIST', 'label' => 'View Full Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ];
                break;

            case 'ROUTE_AMENITIES':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? 'your route');
                $replyText = "⛽ **Fuel, Food & Repair Stops for {$dest}**\n\n" .
                    "• **Fuel Planning Strategy:**\n" .
                    "  - On major National Highways (NH44, NH48, NH544, NH66), fuel pumps (Indian Oil, HP, Bharat Petroleum) appear every 15-25 km.\n" .
                    "  - High Himalayas warning: Tandi (Lahaul) is the LAST petrol pump for 365 km until Karu near Leh. Always carry 10L extra fuel in certified jerry cans for Ladakh / Spiti circuits.\n\n" .
                    "• **Recommended Highway Food Culture:**\n" .
                    "  - South India (NH48/NH79): Murugan Idli, A2B, and highway vegetarian restaurants with dedicated motorcycle parking.\n" .
                    "  - North India (NH44): Murthal dhabas (Amrik Sukhdev, Mannat) for 24/7 paranthas and tea.\n\n" .
                    "• **Mechanic & Puncture Support:**\n" .
                    "  - Local roadside puncture stalls ('Puncture Wala') exist near almost every toll plaza and highway bypass.\n" .
                    "  - For tubeless tires, carry your own repair kit — you can plug a puncture yourself in under 10 minutes without removing the wheel!";
                break;

            case 'BIKE_RECOMMENDATION':
                $dest = strtolower($params['destination'] ?: ($sessionContext['destination'] ?? 'General touring'));
                $isMountain = str_contains($dest, 'ladakh') || str_contains($dest, 'spiti') || str_contains($dest, 'ooty') || str_contains($dest, 'munnar') || str_contains($dest, 'himalaya');

                if ($isMountain) {
                    $replyText = "🏍️ **Best Motorcycles for Mountain & High-Altitude Touring ({$dest})**\n\n" .
                        "1. **Adventure Category (Best Overall):**\n" .
                        "   • **Royal Enfield Himalayan 450:** 40 PS power, 230mm ground clearance, liquid-cooled, superb suspension for broken roads and water crossings.\n" .
                        "   • **KTM 390 Adventure:** Sharp handling, electronic traction control, high highway cruising speed.\n" .
                        "   • **BMW G310GS:** Plush inverted suspension, comfortable rider triangle.\n\n" .
                        "2. **Dual-Sport / Lightweight:**\n" .
                        "   • **Hero XPulse 200 4V:** Extremely light (158 kg), cheap to repair, effortless in sand, rocks, and mud.\n\n" .
                        "3. **Cruiser / Modern Classic:**\n" .
                        "   • **RE Hunter 350 / Classic 350:** Excellent low-end torque for ghat hairpins; avoid very rough off-road terrain.";
                } else {
                    $replyText = "🏍️ **Best Motorcycles for Highway & Coastal Touring**\n\n" .
                        "• **Highway Cruisers:** Royal Enfield Interceptor 650, Super Meteor 650, Bajaj Dominar 400.\n" .
                        "• **All-Rounders:** Triumph Scrambler 400X, TVS Ronin, Yamaha MT-15, Honda CB350.\n" .
                        "Key touring features to prioritize: Comfortable upright ergonomics, windshield visor, luggage racks, and tubeless tires.";
                }
                break;

            case 'PACKING_TIPS':
                $replyText = "🎒 **Motorcycle Touring Packing Essentials Checklist**\n\n" .
                    "• **Luggage Setup:** Waterproof tail bag (40L-50L) or saddlebags + tank bag with rain cover.\n" .
                    "• **Riding Gear (All-The-Gear-All-The-Time):**\n" .
                    "  - ECE 22.06 certified full-face helmet with pinlock anti-fog visor.\n" .
                    "  - All-weather riding jacket with Level 2 armor.\n" .
                    "  - Riding pants with knee and hip protectors.\n" .
                    "  - Waterproof leather/textile riding gloves.\n" .
                    "  - Ankle-protecting waterproof riding boots.\n" .
                    "• **Layering for Mountains:** Thermal base layer, fleece mid-layer, windproof rain shell.\n" .
                    "• **Electronics:** High-capacity power bank, waterproof phone mount with vibration dampener, action camera mount.\n" .
                    "• **Tool Roll:** Compact tire inflator, tire pressure gauge, allen keys, zip ties, duct tape, chain lube.";
                break;

            case 'HOW_TO_CONNECT':
                $replyText = "🤝 **How RouteMate Riding Partner Connect Works**\n\n" .
                    "1. **Find Riders:** Go to the **Riders** tab to see riders travelling towards the same destination or along the same highway.\n" .
                    "2. **Send Connection Request:** Tap 'Connect as Riding Partner' to invite them.\n" .
                    "3. **Acceptance & Shared Session:** When they accept, you become connected partners.\n" .
                    "4. **Dynamic On-Route Meeting Point:** RouteMate calculates where both routes intersect and suggests a safe joining point with parking.\n" .
                    "5. **Live Group GPS Navigation:** Track each other in real-time on the shared map with speed, distance, and direct emergency call buttons.";

                $suggestedActions = [
                    ['actionId' => 'FIND_RIDERS', 'label' => 'Explore Matching Riders', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
                ];
                break;

            case 'FIND_PARTNERS':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? '');
                $budgetNum = (float)($params['budget'] ?: ($sessionContext['budget'] ?? 5000));
                $partners = $this->compatEngine->findCompatiblePartners($userId, $dest ?: 'all', null, $budgetNum);

                if (!empty($partners)) {
                    $headerDesc = $dest ? " for {$dest}" : " from Our Active Riding Community";
                    $replyText = "👥 **Compatible RouteMate Riders{$headerDesc}:**\n\n";
                    foreach ($partners as $idx => $p) {
                        $num = $idx + 1;
                        $bikeName = $p['motorcycle'] ?? 'Touring Motorcycle';
                        $verifiedBadge = !empty($p['is_verified']) ? " ✅ Verified" : "";
                        $mentorBadge = !empty($p['is_willing_to_mentor']) ? " | 🎓 Mentor" : "";
                        $loc = !empty($p['city']) ? $p['city'] : ($p['destination'] ?? 'India');
                        $replyText .= "**{$num}. {$p['full_name']}**{$verifiedBadge} (Compatibility: **{$p['compatibility_score']}%**)\n" .
                            "   • **Motorcycle:** {$bikeName}{$mentorBadge}\n" .
                            "   • **Location / Route:** {$loc}\n" .
                            "   • **Experience:** " . ($p['experience'] ?? 'Intermediate') . " | Budget: ₹" . number_format((int)$p['budget']) . "\n" .
                            "   • *{$p['compatibility_explanation']}*\n\n";
                    }
                    $replyText .= "Go to the **Riders** tab to send a partnership invitation or start a team!";
                    $payload = ['compatible_riders' => $partners];
                } else {
                    $replyText = "No other riders currently match your search.\n\n" .
                        "You can create a new Riding Team from the Home screen or Riders tab to invite riders!";
                }

                $suggestedActions = [
                    ['actionId' => 'FIND_RIDERS', 'label' => 'Open Riders Tab', 'icon' => '👥', 'actionType' => 'FIND_RIDERS', 'params' => ['destination' => $dest ?: 'all']]
                ];
                if (!empty($dest)) {
                    $sessionContext['destination'] = $dest;
                }
                break;

            case 'CHECK_WEATHER':
                $dest = $params['destination'] ?: ($sessionContext['destination'] ?? 'Ooty');
                $dGeo = $this->geocoding->geocode($dest);
                if ($dGeo) {
                    $wData = $this->weather->getWeather($dGeo['lat'], $dGeo['lon']);
                    if ($wData) {
                        $analysis = $this->weatherEngine->analyze($wData, $wData);
                        $replyText = "🌤️ **Live Weather Forecast for {$dest} (Source: Open-Meteo):**\n\n" .
                            "• **Current Conditions:** {$wData['condition']} {$wData['icon']} ({$wData['temperature']}°C)\n" .
                            "• **Wind Speed:** {$wData['wind_speed_kmh']} km/h\n" .
                            "• **Rider Weather Rating:** {$analysis['ride_weather_rating']}\n\n" .
                            (!empty($analysis['warnings']) ? "⚠️ **Advisory:** " . $analysis['warnings'][0]['title'] . " — " . $analysis['warnings'][0]['description'] : "Conditions are favorable for motorcycle touring.");
                        $payload = [
                            'location' => $dest,
                            'coordinates' => ['lat' => $dGeo['lat'], 'lon' => $dGeo['lon']],
                            'weather' => $wData,
                            'analysis' => $analysis
                        ];
                    } else {
                        $replyText = "Could not retrieve live weather for {$dest}. Please check your connection.";
                    }
                } else {
                    $replyText = "Please tell me which city's weather you'd like to check (e.g. 'Weather in Ooty').";
                }
                break;

            case 'CALCULATE_BUDGET':
                $origin = $this->resolveOrigin($params['origin'] ?? '', $input, $userId, $db, $sessionContext);
                $dest = $this->resolveDestination($params['destination'] ?? '', $sessionContext, 'Bangalore');
                $days = $params['days'] ?: ($sessionContext['days'] ?? 3);
                $riders = $params['riders'] ?: ($sessionContext['riders'] ?? 1);
                $budget = $params['budget'] ?: ($sessionContext['budget'] ?? 5000);

                // Check user's preferred mileage or profile
                $mileage = !empty($params['bike_mileage']) ? (float)$params['bike_mileage'] : 35.0;
                $fuelPrice = !empty($params['fuel_price']) ? (float)$params['fuel_price'] : 102.50;

                $oGeo = $this->geocoding->geocode($origin);
                $dGeo = $this->geocoding->geocode($dest);
                $dist = 550.0;

                if ($oGeo && $dGeo) {
                    $r = $this->routing->calculateRoute($oGeo['lat'], $oGeo['lon'], $dGeo['lat'], $dGeo['lon']);
                    if ($r && !empty($r['routes'][0]['distance_km'])) {
                        $dist = (float)$r['routes'][0]['distance_km'];
                    }
                }

                $bCalc = $this->budgetEngine->calculate($dist, $days, $riders, $mileage, $fuelPrice, $budget);

                $replyText = "💰 **Motorcycle Travel Budget Calculation ({$origin} → {$dest})**\n\n" .
                    "• **Distance:** {$bCalc['distance_km']} km ({$days} days, {$riders} rider)\n" .
                    "• **Fuel Math:** {$bCalc['fuel_liters_required']} Litres @ ₹" . number_format($fuelPrice, 2) . " = ₹" . number_format($bCalc['fuel_cost']) . "\n" .
                    "• **Food & Meals:** ₹" . number_format($bCalc['food_cost']) . "\n" .
                    "• **Stay & Accommodation:** ₹" . number_format($bCalc['accommodation_cost']) . "\n" .
                    "• **Tolls & Parking:** ₹" . number_format($bCalc['tolls_and_entry_tax']) . "\n" .
                    "• **Emergency Buffer:** ₹" . number_format($bCalc['emergency_reserve']) . "\n\n" .
                    "**Total Estimated Cost:** ₹" . number_format($bCalc['total_estimated_cost']) . " (₹" . number_format($bCalc['per_rider_cost']) . " / rider)\n\n" .
                    "💡 *{$bCalc['budget_advice']}*";

                $payload = $bCalc;
                $sessionContext['origin'] = $origin;
                $sessionContext['destination'] = $dest;
                $sessionContext['budget'] = $budget;
                $sessionContext['days'] = $days;
                break;

            case 'FUEL_CALCULATION':
                $distKm = null;
                if (!empty($params['distance_km'])) {
                    $distKm = (float)$params['distance_km'];
                } elseif (!empty($sessionContext['distance_km'])) {
                    $distKm = (float)$sessionContext['distance_km'];
                } else {
                    $origin = $this->resolveOrigin($params['origin'] ?? '', $input, $userId, $db, $sessionContext);
                    $dest = $this->resolveDestination($params['destination'] ?? '', $sessionContext, 'Bangalore');
                    $oGeo = $this->geocoding->geocode($origin);
                    $dGeo = $this->geocoding->geocode($dest);
                    if ($oGeo && $dGeo) {
                        $r = $this->routing->calculateRoute($oGeo['lat'], $oGeo['lon'], $dGeo['lat'], $dGeo['lon']);
                        if ($r && !empty($r['routes'][0]['distance_km'])) {
                            $distKm = (float)$r['routes'][0]['distance_km'];
                        }
                    }
                    if ($distKm === null) {
                        $distKm = 550.0;
                    }
                }

                $mileage = !empty($params['bike_mileage']) ? (float)$params['bike_mileage'] : 35.0;
                $fuelPrice = 102.50; // INR per Litre

                // Math: Distance / Mileage = Litres
                $litresNeeded = round($distKm / $mileage, 1);
                $totalFuelCost = round($litresNeeded * $fuelPrice);
                $bufferLitres = round($litresNeeded * 0.15, 1);
                $bufferCost = round($bufferLitres * $fuelPrice);

                $routeDesc = !empty($sessionContext['origin']) && !empty($sessionContext['destination']) 
                    ? " ({$sessionContext['origin']} → {$sessionContext['destination']})" 
                    : "";

                $replyText = "⛽ **Motorcycle Fuel Calculation{$routeDesc}**\n\n" .
                    "• **Total Distance:** **{$distKm} km**\n" .
                    "• **Motorcycle Mileage:** **{$mileage} km/L**\n" .
                    "• **Fuel Required:** **{$litresNeeded} Litres** ({$distKm} km ÷ {$mileage} km/L)\n" .
                    "• **Average Fuel Price:** ₹" . number_format($fuelPrice, 2) . " / Litre\n" .
                    "• **Estimated Fuel Cost:** **₹" . number_format($totalFuelCost) . "**\n\n" .
                    "💡 **Touring Fuel Strategy & Reserve:**\n" .
                    "• **Recommended Safety Buffer:** Keep an extra **{$bufferLitres} L (₹" . number_format($bufferCost) . ")** for mountain climbs, headwinds, or detours.\n" .
                    "• **Refuelling Interval:** Refuel every 200–250 km rather than running to reserve in rural stretches.\n" .
                    "• Total budget with safety margin: **₹" . number_format($totalFuelCost + $bufferCost) . "**";

                $payload = [
                    'distance_km' => $distKm,
                    'mileage' => $mileage,
                    'fuel_litres' => $litresNeeded,
                    'fuel_price_per_litre' => $fuelPrice,
                    'total_fuel_cost' => $totalFuelCost,
                    'safety_buffer_cost' => $bufferCost
                ];

                $suggestedActions = [
                    ['actionId' => 'BUDGET', 'label' => 'Full Trip Budget Breakdown', 'icon' => '💰', 'actionType' => 'BUDGET'],
                    ['actionId' => 'STOPS', 'label' => 'Fuel Pumps on Route', 'icon' => '⛽', 'actionType' => 'STOPS']
                ];

                $sessionContext['distance_km'] = $distKm;
                break;

            case 'RECOMMEND_ROUTE':
                $origin = $this->resolveOrigin($params['origin'] ?? '', $input, $userId, $db, $sessionContext);
                $dest = $this->resolveDestination($params['destination'] ?? '', $sessionContext, 'Bangalore');
                $oGeo = $this->geocoding->geocode($origin);
                $dGeo = $this->geocoding->geocode($dest);

                if ($oGeo && $dGeo) {
                    $routesData = $this->routing->calculateRoute($oGeo['lat'], $oGeo['lon'], $dGeo['lat'], $dGeo['lon']);
                    if ($routesData && !empty($routesData['routes'])) {
                        $evaluated = $this->routeEngine->evaluateRoutes($routesData['routes']);
                        $top = $evaluated['routes'][0];
                        $replyText = "🛣️ **Route Evaluation ({$origin} → {$dest}):**\n\n" .
                            "• **Recommended Choice:** {$top['category']} — {$top['distance_km']} km ({$top['duration_formatted']})\n" .
                            "• **Road Quality Score:** {$top['recommendation_score']} / 100\n" .
                            ($evaluated['has_alternatives'] ? "• " . (count($evaluated['routes']) - 1) . " alternative route(s) analyzed.\n\n" : "\n") .
                            "Tap 'Start GPS Navigation' to navigate this verified road route.";

                        $payload = [
                            'origin' => $origin,
                            'destination' => $dest,
                            'origin_coords' => ['lat' => $oGeo['lat'], 'lon' => $oGeo['lon']],
                            'destination_coords' => ['lat' => $dGeo['lat'], 'lon' => $dGeo['lon']],
                            'routes_data' => $evaluated,
                            'primary_geometry' => $top['coordinates']
                        ];

                        $suggestedActions = [
                            ['actionId' => 'START_NAV', 'label' => 'Start GPS Navigation', 'icon' => '🧭', 'actionType' => 'NAVIGATE'],
                            ['actionId' => 'VIEW_STOPS', 'label' => 'Places on the Way', 'icon' => '📍', 'actionType' => 'STOPS']
                        ];

                        $sessionContext['origin'] = $origin;
                        $sessionContext['destination'] = $dest;
                    } else {
                        $replyText = "Could not find a valid road route between {$origin} and {$dest}.";
                    }
                } else {
                    $replyText = "Please specify starting city and destination (e.g. 'Route from Chennai to Ooty').";
                }
                break;

            case 'SAFETY_CHECKLIST':
                $bike = $params['bike_model'] ?: ($sessionContext['bike_model'] ?? null);
                $checklist = $this->checklistEngine->generateChecklist($params['days'] ?: 3, $params['destination'] ?: 'General', null, $bike);
                
                $replyText = "📋 **Personalized Pre-Ride Inspection & Safety Checklist" . ($bike ? " for {$bike}" : "") . ":**\n\n";
                $catLabels = [
                    'bike_inspection' => '🛠️ Bike Inspection (T-CLOCS)',
                    'riding_gear' => '🛡️ Riding Gear (ATGATT)',
                    'documents' => '📄 Documents & Permits',
                    'emergency_kit' => '🩹 Emergency & Repair Kit',
                    'weather_specific' => '🌦️ Route & Weather Specific'
                ];
                foreach ($catLabels as $key => $title) {
                    if (!empty($checklist[$key])) {
                        $replyText .= "**{$title}:**\n";
                        foreach ($checklist[$key] as $item) {
                            $req = ($item['required'] ?? false) ? ' *(Mandatory)*' : '';
                            $replyText .= "• [ ] {$item['item']}{$req}\n";
                        }
                        $replyText .= "\n";
                    }
                }

                $payload = ['safety_checklist' => $checklist];
                $suggestedActions = [
                    ['actionId' => 'CHECKLIST', 'label' => 'Pre-Ride Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST'],
                    ['actionId' => 'EMERGENCY_SOS', 'label' => 'Emergency SOS Settings', 'icon' => '🚨', 'actionType' => 'SOS']
                ];
                break;

            case 'MOTORCYCLE_MAINTENANCE':
                $kAns = $this->knowledgeEngine->answer($query, $sessionContext);
                if ($kAns) {
                    $replyText = $kAns['text'];
                    if (!empty($kAns['actions'])) {
                        $suggestedActions = $kAns['actions'];
                    }
                    break;
                }

                $qLower = strtolower($query);
                if (str_contains($qLower, 'chain')) {
                    $replyText = "⛓️ **Motorcycle Drive Chain Maintenance Guide**\n\n" .
                        "• **Cleaning Interval:** Every **500 km** (or immediately after riding through rain/slush).\n" .
                        "• **Cleaning Agent:** Use kerosene or dedicated O-ring/X-ring safe chain cleaner with a 3-sided grunge brush. *Never use petrol or diesel, as they degrade rubber O-rings.*\n" .
                        "• **Lubrication:** Spray chain lube on the **inside** of the lower chain run right after a ride when the chain is warm. Allow 20–30 minutes for the carrier solvent to evaporate before riding to prevent fling-off.\n" .
                        "• **Chain Slack:** Measure midway between sprockets with the bike on side stand. Standard slack is **25 mm to 30 mm** (refer to your swingarm sticker).";
                } elseif (str_contains($qLower, 'tire') || str_contains($qLower, 'tyre') || str_contains($qLower, 'pressure')) {
                    $replyText = "🛞 **Motorcycle Tire Pressure Recommendations**\n\n" .
                        "• **Solo Highway Cruising:**\n" .
                        "  - Front: **28 – 32 PSI** (cold reading)\n" .
                        "  - Rear: **32 – 36 PSI** (cold reading)\n" .
                        "• **With Pillion / Heavy Luggage:**\n" .
                        "  - Add **+2 to +3 PSI** to the rear tire (e.g. 38–40 PSI) to prevent tire carcass overheating and sidewall squirm.\n" .
                        "• **Ghat Roads / Off-Road Dirt:**\n" .
                        "  - Lower pressure by 2–3 PSI for wider contact patch and improved grip on wet tarmac or trails.\n" .
                        "• **Inspection Tip:** Always check pressure in the morning before riding (cold tire reading). Check tread depth: minimum 2mm remaining.";
                } elseif (str_contains($qLower, 'oil')) {
                    $replyText = "🛢️ **Engine Oil Maintenance for Touring Motorcycles**\n\n" .
                        "• **Oil Grade:** 10W-40, 10W-50, or 15W-50 fully synthetic (JASO MA2 rating for wet clutches).\n" .
                        "• **Change Interval:** Every **5,000 – 7,000 km** for fully synthetic oil (or once every 6 months).\n" .
                        "• **Level Inspection:** Check with the bike held vertical on level ground (or center stand). Oil level should sit midway between MIN and MAX marks on the sight glass.\n" .
                        "• Always replace the oil filter during each oil change.";
                } else {
                    $replyText = "🛠️ **Pre-Touring Motorcycle Maintenance Checklist**\n\n" .
                        "• **Tires:** Check cold pressure (30F / 36R PSI) and inspect for embedded nails or cuts.\n" .
                        "• **Chain:** Clean, lubricated, and adjusted to 25–30mm slack.\n" .
                        "• **Brakes:** Front and rear pads must have >2mm friction material; check brake fluid reservoir levels.\n" .
                        "• **Cables & Levers:** Lubricate clutch and throttle cables; ensure smooth freeplay.\n" .
                        "• **Electricals:** Test high/low beam, indicators, brake lights, and horn.";
                }

                $suggestedActions = [
                    ['actionId' => 'CHECKLIST', 'label' => 'Full Pre-Ride Inspection Checklist', 'icon' => '📋', 'actionType' => 'CHECKLIST']
                ];
                break;

            default:
                // 1. Try external LLM (Gemini / OpenAI) if configured
                $llmResult = $this->llmService->generateResponse($query, $sessionContext);
                if ($llmResult !== null && trim($llmResult) !== '') {
                    $replyText = $llmResult;
                    $suggestedActions = [
                        ['actionId' => 'PLAN_TRIP', 'label' => 'Plan Itinerary', 'icon' => '🏍️', 'actionType' => 'PLANNER'],
                        ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riders', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
                    ];
                } else {
                    // 2. Comprehensive Motorcycle Touring Knowledge & Q&A Engine
                    $kResult = $this->knowledgeEngine->answer($query, $sessionContext);
                    if ($kResult) {
                        $replyText = $kResult['text'];
                        if (!empty($kResult['actions'])) {
                            $suggestedActions = $kResult['actions'];
                        }
                    } else {
                        $replyText = "Hello Rider! 🏍️ I am your RouteMate AI Travel Assistant.\n\nAsk me about trip planning, road distances, riding gear, tire pressure, fuel math, or motorcycle safety!";
                    }
                }
                break;
            }
        } catch (\Throwable $e) {
            error_log("AiController ask exception: " . $e->getMessage() . " at " . $e->getFile() . ":" . $e->getLine() . "\n" . $e->getTraceAsString());
            $kFallback = $this->knowledgeEngine->answer($query, $sessionContext);
            $replyText = $kFallback['text'] ?? "🏍️ **RouteMate AI Travel Assistant**\n\nI am currently analyzing road conditions and planning options for *\"" . htmlspecialchars($query) . "\"*.\n\nTell me your starting point and destination, or ask about riding gear, tire pressure, or fuel math!";
            $suggestedActions = $kFallback['actions'] ?? [
                ['actionId' => 'PLAN_TRIP', 'label' => 'Plan Itinerary', 'icon' => '🏍️', 'actionType' => 'PLANNER'],
                ['actionId' => 'FIND_RIDERS', 'label' => 'Find Riders', 'icon' => '👥', 'actionType' => 'FIND_RIDERS']
            ];
            $intent = 'GENERAL';
        }

        // 4. Save Session Memory back to Database (Scalar fields only)
        if ($conversationId > 0 && !empty($sessionContext)) {
            $updConv = $db->prepare('UPDATE ai_conversations SET context_json = :ctx WHERE id = :cid');
            $updConv->execute([
                'ctx' => json_encode($sessionContext),
                'cid' => $conversationId
            ]);
        }

        // Record Assistant Message safely without crashing on huge payloads
        try {
            $storedPayload = $payload;
            if (is_array($storedPayload)) {
                if (isset($storedPayload['primary_route_geometry']) && count($storedPayload['primary_route_geometry']) > 300) {
                    $step = (int)ceil(count($storedPayload['primary_route_geometry']) / 200);
                    $sampled = [];
                    for ($i = 0; $i < count($storedPayload['primary_route_geometry']); $i += $step) {
                        $sampled[] = $storedPayload['primary_route_geometry'][$i];
                    }
                    $storedPayload['primary_route_geometry'] = $sampled;
                }
                unset($storedPayload['route_recommendations']);
            }
            $payloadJson = $storedPayload ? json_encode($storedPayload) : null;

            $msgStmt = $db->prepare('INSERT INTO ai_messages (conversation_id, sender_type, message, intent, payload_json) VALUES (:cid, "assistant", :msg, :intent, :payload)');
            $msgStmt->execute([
                'cid' => $conversationId,
                'msg' => $replyText,
                'intent' => $intent,
                'payload' => $payloadJson
            ]);
        } catch (\Throwable $e) {
            // Non-fatal: ensures user gets response even if database message logging encounters an issue
        }

        Response::success([
            'conversation_id' => $conversationId,
            'intent' => $intent,
            'message' => $replyText,
            'payload' => $payload,
            'extracted_parameters' => $params,
            'route_stops' => $routeStops,
            'suggested_actions' => $suggestedActions,
            'itinerary_days' => $itineraryDays
        ], 'AI Response generated');
    }

    /**
     * POST /api/ai/plan-trip
     * End-to-end structured motorcycle trip planning
     */
    public function planTrip(): void {
        $userId = $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();

        $result = $this->tripEngine->planTrip($input, $userId);
        if ($result['success'] ?? false) {
            Response::success($result, 'Trip plan generated successfully');
        } else {
            Response::error($result['message'] ?? 'Could not generate trip plan', 400);
        }
    }

    /**
     * POST /api/ai/recommend-route
     * Evaluates multiple route alternatives between origin and destination
     */
    public function recommendRoute(): void {
        $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();
        $origin = trim((string)($input['start_location'] ?? $input['origin'] ?? ''));
        $destination = trim((string)($input['destination'] ?? ''));

        if ($origin === '' || $destination === '') {
            Response::error('Both start_location and destination are required', 400);
            return;
        }

        $oGeo = $this->geocoding->geocode($origin);
        $dGeo = $this->geocoding->geocode($destination);

        if (!$oGeo || !$dGeo) {
            Response::error('Unable to locate specified coordinates for route recommendation', 400);
            return;
        }

        $routesData = $this->routing->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
        if (!$routesData || empty($routesData['routes'])) {
            Response::error('No viable road routes found between locations', 404);
            return;
        }

        $evaluated = $this->routeEngine->evaluateRoutes($routesData['routes']);
        Response::success($evaluated, 'Route recommendations evaluated successfully');
    }

    /**
     * POST /api/ai/analyze-weather
     * Live weather evaluation along ride corridor
     */
    public function analyzeWeather(): void {
        $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();
        $destination = trim((string)($input['destination'] ?? ''));
        $origin = trim((string)($input['origin'] ?? ''));

        if ($destination === '') {
            Response::error('Destination parameter is required', 400);
            return;
        }

        $dGeo = $this->geocoding->geocode($destination);
        if (!$dGeo) {
            Response::error("Could not geocode destination '{$destination}'", 400);
            return;
        }

        $destWeather = $this->weather->getWeather((float)$dGeo['lat'], (float)$dGeo['lon']);
        if (!$destWeather) {
            Response::error('Weather service unavailable for destination', 503);
            return;
        }

        $originWeather = $destWeather;
        if ($origin !== '') {
            $oGeo = $this->geocoding->geocode($origin);
            if ($oGeo) {
                $ow = $this->weather->getWeather((float)$oGeo['lat'], (float)$oGeo['lon']);
                if ($ow) {
                    $originWeather = $ow;
                }
            }
        }

        $analysis = $this->weatherEngine->analyze($originWeather, $destWeather);
        Response::success($analysis, 'Weather analysis completed');
    }

    /**
     * POST /api/ai/calculate-budget
     * Precise mathematical motorcycle trip budget computation
     */
    public function calculateBudget(): void {
        $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();

        $dist = (float)($input['distance_km'] ?? 500.0);
        $days = max(1, (int)($input['travel_days'] ?? 1));
        $riders = max(1, (int)($input['number_of_riders'] ?? 1));
        $mileage = !empty($input['bike_mileage']) ? (float)$input['bike_mileage'] : null;
        $fuelPrice = !empty($input['fuel_price']) ? (float)$input['fuel_price'] : null;
        $budget = !empty($input['budget']) ? (float)$input['budget'] : null;

        $breakdown = $this->budgetEngine->calculate($dist, $days, $riders, $mileage, $fuelPrice, $budget);
        Response::success($breakdown, 'Budget breakdown calculated');
    }

    /**
     * GET /api/ai/suggestions
     * Dynamic seasonal prompt chips for motorcycle touring
     */
    public function getSuggestions(): void {
        $month = (int)date('n'); // 1 to 12
        $suggestions = [];

        if ($month >= 6 && $month <= 9) {
            // Monsoon season
            $suggestions = [
                ['id' => 1, 'title' => 'Goa Coastal Monsoon', 'query' => 'Plan a motorcycle trip along coastal Goa during monsoon', 'category' => 'Coastal', 'icon' => '🌊'],
                ['id' => 2, 'title' => 'Munnar Mist & Hills', 'query' => 'What is the weather and road condition for riding to Munnar?', 'category' => 'Ghats', 'icon' => '⛰️'],
                ['id' => 3, 'title' => 'Monsoon Safety Checklist', 'query' => 'What safety gear and pre-ride checks are needed for riding in rain?', 'category' => 'Safety', 'icon' => '🌧️'],
                ['id' => 4, 'title' => 'Bangalore to Coorg Stops', 'query' => 'What places can I visit along the way from Bangalore to Coorg?', 'category' => 'Routes', 'icon' => '📍'],
                ['id' => 5, 'title' => 'Fuel Expense Calculator', 'query' => 'Calculate fuel and food budget for 600 km with 35 kmpl mileage', 'category' => 'Budget', 'icon' => '⛽']
            ];
        } elseif ($month >= 11 || $month <= 2) {
            // Winter season
            $suggestions = [
                ['id' => 1, 'title' => 'Chennai → Ooty Tour', 'query' => 'Plan a motorcycle trip from Chennai to Ooty under ₹6,000 for 3 days', 'category' => 'Ghats', 'icon' => '🏍️'],
                ['id' => 2, 'title' => 'Rajasthan Desert Ride', 'query' => 'Best route and permits for motorcycle tour to Jaisalmer and Thar Desert', 'category' => 'Desert', 'icon' => '🏜️'],
                ['id' => 3, 'title' => 'Best Places This Season', 'query' => 'Best places to travel this season for motorcycle touring', 'category' => 'Seasonal', 'icon' => '🌤️'],
                ['id' => 4, 'title' => 'Solo Rider Safety Guide', 'query' => 'Is this route safe for a solo rider and how to prepare?', 'category' => 'Safety', 'icon' => '🛡️'],
                ['id' => 5, 'title' => 'Find Riding Partners', 'query' => 'Find riders going to Ooty to join a group ride', 'category' => 'Community', 'icon' => '👥']
            ];
        } else {
            // Summer / Spring
            $suggestions = [
                ['id' => 1, 'title' => 'Ladakh Expedition Prep', 'query' => 'Plan a motorcycle trip from Chennai to Ladakh under ₹25,000', 'category' => 'Himalayas', 'icon' => '🏔️'],
                ['id' => 2, 'title' => 'Spiti Valley Permits', 'query' => 'What documents and permits are needed for Spiti Valley and Ladakh?', 'category' => 'Permits', 'icon' => '📄'],
                ['id' => 3, 'title' => 'Places on Way to Ooty', 'query' => 'What places can I visit along the way from Chennai to Ooty?', 'category' => 'Corridor', 'icon' => '📍'],
                ['id' => 4, 'title' => 'High Heat Riding Tips', 'query' => 'Tips for long motorcycle highway rides in hot weather', 'category' => 'Safety', 'icon' => '☀️'],
                ['id' => 5, 'title' => 'Fuel & Budget Breakdown', 'query' => 'How much fuel and budget will I need for 1000 km ride?', 'category' => 'Budget', 'icon' => '💰']
            ];
        }

        Response::success($suggestions, 'Suggestions retrieved');
    }

    /**
     * POST /api/ai/save-plan
     * Persists generated trip plan to database
     */
    public function savePlan(): void {
        $userId = $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();

        $title = trim((string)($input['title'] ?? 'RouteMate Motorcycle Trip Plan'));
        $start = trim((string)($input['start_location'] ?? 'Chennai'));
        $dest = trim((string)($input['destination'] ?? 'Ooty'));
        $startLat = isset($input['start_lat']) ? (float)$input['start_lat'] : null;
        $startLon = isset($input['start_lon']) ? (float)$input['start_lon'] : null;
        $destLat = isset($input['dest_lat']) ? (float)$input['dest_lat'] : null;
        $destLon = isset($input['dest_lon']) ? (float)$input['dest_lon'] : null;
        $travelDate = !empty($input['travel_date']) ? (string)$input['travel_date'] : null;
        $returnDate = !empty($input['return_date']) ? (string)$input['return_date'] : null;
        $travelDays = max(1, (int)($input['travel_days'] ?? 1));
        $bikeModel = !empty($input['bike_model']) ? (string)$input['bike_model'] : 'Touring Motorcycle';
        $bikeMileage = !empty($input['bike_mileage']) ? (float)$input['bike_mileage'] : 35.0;
        $fuelPrice = !empty($input['fuel_price']) ? (float)$input['fuel_price'] : 102.50;
        $budget = !empty($input['budget']) ? (float)$input['budget'] : 5000.0;
        $riders = max(1, (int)($input['number_of_riders'] ?? 1));

        $routeData = is_array($input['route_data'] ?? null) ? json_encode($input['route_data']) : ($input['route_data'] ?? null);
        $weatherData = is_array($input['weather_data'] ?? null) ? json_encode($input['weather_data']) : ($input['weather_data'] ?? null);
        $budgetBreakdown = is_array($input['budget_breakdown'] ?? null) ? json_encode($input['budget_breakdown']) : ($input['budget_breakdown'] ?? null);
        $nearbyPlaces = is_array($input['nearby_places'] ?? null) ? json_encode($input['nearby_places']) : ($input['nearby_places'] ?? null);
        $recommendations = is_array($input['recommendations'] ?? null) ? json_encode($input['recommendations']) : ($input['recommendations'] ?? null);

        $db = Database::getConnection();
        $stmt = $db->prepare('
            INSERT INTO ai_trip_plans (
                user_id, title, start_location, destination,
                start_lat, start_lon, dest_lat, dest_lon,
                travel_date, return_date, travel_days,
                bike_model, bike_mileage, fuel_price, budget, number_of_riders,
                route_data, weather_data, budget_breakdown, nearby_places, recommendations
            ) VALUES (
                :uid, :title, :start, :dest,
                :slat, :slon, :dlat, :dlon,
                :tdate, :rdate, :tdays,
                :bike, :mileage, :fuel, :budget, :riders,
                :rdata, :wdata, :bdata, :pdata, :recdata
            )
        ');

        $stmt->execute([
            'uid' => $userId,
            'title' => $title,
            'start' => $start,
            'dest' => $dest,
            'slat' => $startLat,
            'slon' => $startLon,
            'dlat' => $destLat,
            'dlon' => $destLon,
            'tdate' => $travelDate,
            'rdate' => $returnDate,
            'tdays' => $travelDays,
            'bike' => $bikeModel,
            'mileage' => $bikeMileage,
            'fuel' => $fuelPrice,
            'budget' => $budget,
            'riders' => $riders,
            'rdata' => $routeData,
            'wdata' => $weatherData,
            'bdata' => $budgetBreakdown,
            'pdata' => $nearbyPlaces,
            'recdata' => $recommendations
        ]);

        $newId = (int)$db->lastInsertId();
        Response::success(['id' => $newId], 'Trip plan saved successfully', 201);
    }

    /**
     * GET /api/ai/saved-plans
     * Lists all saved trip plans for authenticated user
     */
    public function getSavedPlans(): void {
        $userId = $this->getAuthenticatedUserId();
        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT id, title, start_location, destination, travel_date, travel_days, budget, number_of_riders, created_at
            FROM ai_trip_plans
            WHERE user_id = :uid
            ORDER BY id DESC
        ');
        $stmt->execute(['uid' => $userId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        Response::success($rows, 'Saved trip plans retrieved');
    }

    /**
     * GET /api/ai/saved-plans/{id}
     * Returns full details of a saved trip plan
     */
    public function getSavedPlanDetails(int $id): void {
        $userId = $this->getAuthenticatedUserId();
        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT * FROM ai_trip_plans WHERE id = :id AND user_id = :uid LIMIT 1');
        $stmt->execute(['id' => $id, 'uid' => $userId]);
        $plan = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$plan) {
            Response::error('Saved trip plan not found', 404);
            return;
        }

        // Decode JSON columns
        foreach (['route_data', 'weather_data', 'budget_breakdown', 'nearby_places', 'recommendations'] as $field) {
            if (!empty($plan[$field]) && is_string($plan[$field])) {
                $plan[$field] = json_decode($plan[$field], true) ?: $plan[$field];
            }
        }

        Response::success($plan, 'Trip plan details retrieved');
    }

    /**
     * DELETE /api/ai/saved-plans/{id}
     * Deletes a saved trip plan
     */
    public function deleteSavedPlan(int $id): void {
        $userId = $this->getAuthenticatedUserId();
        $db = Database::getConnection();

        $stmt = $db->prepare('DELETE FROM ai_trip_plans WHERE id = :id AND user_id = :uid');
        $stmt->execute(['id' => $id, 'uid' => $userId]);

        Response::success(null, 'Saved trip plan deleted');
    }

    /**
     * GET /api/ai/history
     * Returns user conversation sessions with message counts
     */
    public function getHistory(): void {
        $userId = $this->getAuthenticatedUserId();
        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT c.id AS conversation_id, c.title, c.created_at, c.updated_at,
                   COUNT(m.id) AS message_count,
                   SUBSTRING(COALESCE(MAX(CASE WHEN m.sender_type = "assistant" THEN m.message ELSE NULL END), MAX(m.message)), 1, 100) AS last_message
            FROM ai_conversations c
            LEFT JOIN ai_messages m ON m.conversation_id = c.id
            WHERE c.user_id = :uid
            GROUP BY c.id
            ORDER BY c.updated_at DESC
        ');
        $stmt->execute(['uid' => $userId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        Response::success($rows, 'Conversation history retrieved');
    }

    /**
     * DELETE /api/ai/history/{id}
     * Deletes a conversation session
     */
    public function deleteHistory(int $id): void {
        $userId = $this->getAuthenticatedUserId();
        $db = Database::getConnection();

        $stmt = $db->prepare('DELETE FROM ai_conversations WHERE id = :id AND user_id = :uid');
        $stmt->execute(['id' => $id, 'uid' => $userId]);

        Response::success(null, 'Conversation deleted');
    }

    /**
     * POST /api/ai/feedback
     * Records thumbs-up / thumbs-down user ratings on AI responses
     */
    public function feedback(): void {
        $userId = $this->getAuthenticatedUserId();
        $input = $this->getJsonInput();

        $rating = trim((string)($input['rating'] ?? ''));
        if (!in_array($rating, ['up', 'down'], true)) {
            Response::error("Rating must be either 'up' or 'down'", 400);
            return;
        }

        $messageId = !empty($input['message_id']) ? (int)$input['message_id'] : null;
        $conversationId = !empty($input['conversation_id']) ? (int)$input['conversation_id'] : null;
        $comment = !empty($input['comment']) ? trim((string)$input['comment']) : null;

        $db = Database::getConnection();
        $stmt = $db->prepare('
            INSERT INTO ai_feedback (user_id, message_id, conversation_id, rating, comment)
            VALUES (:uid, :mid, :cid, :rating, :comment)
        ');
        $stmt->execute([
            'uid' => $userId,
            'mid' => $messageId,
            'cid' => $conversationId,
            'rating' => $rating,
            'comment' => $comment
        ]);

        Response::success(['id' => (int)$db->lastInsertId()], 'Feedback submitted successfully', 201);
    }

    private function formatRouteStops(array $stops): array {
        $formatted = [];
        foreach ($stops as $idx => $s) {
            $formatted[] = [
                'id' => 'stop_' . ($idx + 1),
                'name' => $s['name'],
                'category' => $s['category'] ?? 'Nature',
                'categoryIcon' => $s['icon'] ?? '📍',
                'description' => $s['description'] ?? '',
                'distanceFromRouteKm' => (float)($s['distance_from_route_km'] ?? 0.0),
                'detourDistanceKm' => (float)($s['detour_distance_km'] ?? 0.0),
                'detourTimeMinutes' => (int)($s['detour_time_minutes'] ?? 0),
                'visitingDuration' => $s['visiting_duration'] ?? '1 hr',
                'bestTimeToVisit' => $s['best_time_to_visit'] ?? 'Morning',
                'entryFee' => $s['entry_fee'] ?? 'Free',
                'lat' => (float)($s['lat'] ?? 0.0),
                'lon' => (float)($s['lon'] ?? 0.0),
                'imageTag' => $s['image_tag'] ?? 'ic_mountain',
                'imageUrl' => '',
                'isMotorcycleRecommended' => (bool)($s['motorcycle_friendly'] ?? true),
                'riderTip' => $s['rider_tip'] ?? '',
                'isAddedToRoute' => false,
                'stopOrder' => $idx + 1
            ];
        }
        return $formatted;
    }

    private function buildDailyItinerary(string $origin, string $dest, int $days, float $totalDistanceKm, array $stops): array {
        $itinerary = [];
        $dailyDistance = round($totalDistanceKm / $days, 1);

        for ($day = 1; $day <= $days; $day++) {
            $dayTitle = "Day {$day} of {$days}";
            $segment = "";
            $stay = "";
            $highlights = [];

            if ($days === 1) {
                $segment = "{$origin} → {$dest}";
                $stay = "{$dest} (Night stay / base camp)";
                $highlights = ["Direct highway ride", "Scenic ascent into {$dest}"];
            } elseif ($day === 1) {
                $segment = "{$origin} → First Waypoint";
                $stay = "En-route hotel / midway town";
                $highlights = ["Departure from {$origin}", "Smooth highway cruising & morning breakfast stop"];
            } elseif ($day === $days) {
                $segment = "Final Approach → {$dest}";
                $stay = "{$dest} (Destination)";
                $highlights = ["Mountain / coastal arrival", "Sunset viewpoint at {$dest}"];
            } else {
                $segment = "Midway Corridor Exploration";
                $stay = "Midway scenic town";
                $highlights = ["Intermediate valley curves", "Heritage & nature photography"];
            }

            // Distribute corridor stops across days
            $stopsForDay = array_slice($stops, ($day - 1) * 3, 3);
            foreach ($stopsForDay as $s) {
                $highlights[] = "Visit {$s['name']} ({$s['visitingDuration']})";
            }

            $itinerary[] = [
                'dayNumber' => $day,
                'title' => $dayTitle,
                'routeSegment' => $segment,
                'distanceKm' => $dailyDistance,
                'highlights' => $highlights,
                'stayLocation' => $stay,
                'fuelAdvice' => "Check tire PSI and refuel before midday."
            ];
        }

        return $itinerary;
    }
}

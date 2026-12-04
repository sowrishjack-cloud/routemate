<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use RouteMate\Services\AiIntelligence\LearnedCompatibilityService;
use RouteMate\Services\AiIntelligence\BestTimeToRideService;
use RouteMate\Services\AiIntelligence\TripCostPredictionService;
use RouteMate\Services\AiIntelligence\RidingBehaviourService;
use RouteMate\Services\AiIntelligence\TrustAndSafetyService;
use PDO;

class AiIntelligenceController {

    public function compatibility(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;

        $dest = isset($input['destination']) ? trim((string)$input['destination']) : null;
        $date = isset($input['travel_date']) ? trim((string)$input['travel_date']) : null;
        $budget = isset($input['budget']) && is_numeric($input['budget']) ? (float)$input['budget'] : null;

        $service = new LearnedCompatibilityService();
        $result = $service->getCompatibleRiders($userId, $dest, $date, $budget);

        // Enrich with explicit rider preferences comparison (never from private chats)
        $db = Database::getConnection();
        $myPrefStmt = $db->prepare('SELECT punctuality_pref, speed_comfort, communication_pref, riding_styles, preferred_departure_time, break_frequency, daily_distance_km FROM rider_profiles WHERE user_id = :uid LIMIT 1');
        $myPrefStmt->execute(['uid' => $userId]);
        $myPrefs = $myPrefStmt->fetch(PDO::FETCH_ASSOC) ?: [];
        $result['my_preferences'] = $myPrefs;

        if (!empty($result['matches']) && is_array($result['matches'])) {
            $pIds = array_values(array_filter(array_map(fn($m) => (int)($m['user_id'] ?? $m['id'] ?? 0), $result['matches'])));
            if (!empty($pIds)) {
                $placeholders = implode(',', array_fill(0, count($pIds), '?'));
                $pStmt = $db->prepare("SELECT user_id, punctuality_pref, speed_comfort, communication_pref, riding_styles, preferred_departure_time, break_frequency, daily_distance_km FROM rider_profiles WHERE user_id IN ($placeholders)");
                $pStmt->execute($pIds);
                $byUser = [];
                foreach ($pStmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
                    $byUser[(int)$row['user_id']] = $row;
                }
                foreach ($result['matches'] as &$m) {
                    $pid = (int)($m['user_id'] ?? $m['id'] ?? 0);
                    $pp = $byUser[$pid] ?? [];
                    $m['punctuality_compat'] = (!empty($myPrefs['punctuality_pref']) && !empty($pp['punctuality_pref']))
                        ? ($myPrefs['punctuality_pref'] === $pp['punctuality_pref'] ? 'High Match' : 'Different Pace')
                        : 'Not Set';
                    $m['speed_compat'] = (!empty($myPrefs['speed_comfort']) && !empty($pp['speed_comfort']))
                        ? ($myPrefs['speed_comfort'] === $pp['speed_comfort'] ? 'Aligned' : 'Moderate Difference')
                        : 'Not Set';
                    $m['communication_compat'] = (!empty($myPrefs['communication_pref']) && !empty($pp['communication_pref']))
                        ? ($myPrefs['communication_pref'] === $pp['communication_pref'] ? 'Aligned' : 'Balanced')
                        : 'Not Set';
                }
                unset($m);
            }
        }

        Response::success($result, 'Rider trust and compatibility computed');
    }

    public function riderPreferences(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        if ($_SERVER['REQUEST_METHOD'] === 'GET') {
            $stmt = $db->prepare('SELECT punctuality_pref, speed_comfort, communication_pref, riding_styles, preferred_departure_time, break_frequency, daily_distance_km FROM rider_profiles WHERE user_id = :uid LIMIT 1');
            $stmt->execute(['uid' => $userId]);
            $row = $stmt->fetch(PDO::FETCH_ASSOC) ?: [];
            Response::success($row, 'Rider AI preferences retrieved');
        }

        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        if (!empty($input['reset'])) {
            $upd = $db->prepare('UPDATE rider_profiles SET punctuality_pref = NULL, speed_comfort = NULL, communication_pref = NULL, break_frequency = NULL, daily_distance_km = NULL WHERE user_id = :uid');
            $upd->execute(['uid' => $userId]);
            Response::success(['reset' => true], 'Rider preferences reset');
        }

        $punctuality = trim((string)($input['punctuality_pref'] ?? ''));
        $speed = trim((string)($input['speed_comfort'] ?? ''));
        $comm = trim((string)($input['communication_pref'] ?? ''));
        $styles = trim((string)($input['riding_styles'] ?? ''));
        $departure = trim((string)($input['preferred_departure_time'] ?? ''));
        $breakFreq = trim((string)($input['break_frequency'] ?? ''));
        $dailyKm = isset($input['daily_distance_km']) && is_numeric($input['daily_distance_km']) ? (int)$input['daily_distance_km'] : null;

        $check = $db->prepare('SELECT id FROM rider_profiles WHERE user_id = :uid LIMIT 1');
        $check->execute(['uid' => $userId]);
        if ($check->fetch()) {
            $upd = $db->prepare('
                UPDATE rider_profiles
                SET punctuality_pref = COALESCE(NULLIF(:p, ""), punctuality_pref),
                    speed_comfort = COALESCE(NULLIF(:s, ""), speed_comfort),
                    communication_pref = COALESCE(NULLIF(:c, ""), communication_pref),
                    riding_styles = COALESCE(NULLIF(:st, ""), riding_styles),
                    preferred_departure_time = COALESCE(NULLIF(:dt, ""), preferred_departure_time),
                    break_frequency = COALESCE(NULLIF(:bf, ""), break_frequency),
                    daily_distance_km = COALESCE(:dk, daily_distance_km)
                WHERE user_id = :uid
            ');
            $upd->execute([
                'p' => $punctuality, 's' => $speed, 'c' => $comm,
                'st' => $styles, 'dt' => $departure, 'bf' => $breakFreq,
                'dk' => $dailyKm, 'uid' => $userId
            ]);
        } else {
            $ins = $db->prepare('
                INSERT INTO rider_profiles (user_id, punctuality_pref, speed_comfort, communication_pref, riding_styles, preferred_departure_time, break_frequency, daily_distance_km)
                VALUES (:uid, :p, :s, :c, :st, :dt, :bf, :dk)
            ');
            $ins->execute([
                'uid' => $userId,
                'p' => $punctuality ?: null, 's' => $speed ?: null, 'c' => $comm ?: null,
                'st' => $styles ?: null, 'dt' => $departure ?: null, 'bf' => $breakFreq ?: null,
                'dk' => $dailyKm
            ]);
        }

        Response::success([
            'punctuality_pref' => $punctuality,
            'speed_comfort' => $speed,
            'communication_pref' => $comm,
            'riding_styles' => $styles,
            'preferred_departure_time' => $departure,
            'break_frequency' => $breakFreq,
            'daily_distance_km' => $dailyKm
        ], 'Rider preferences saved');
    }

    public function bestTimeToRide(): void {
        AuthMiddleware::authenticate(false);
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $destination = trim((string)($input['destination'] ?? ''));
        if ($destination === '') {
            Response::error('Destination is required', 422);
        }
        $startingLocation = isset($input['starting_location']) ? trim((string)$input['starting_location']) : null;
        $travelDate = isset($input['travel_date']) ? trim((string)$input['travel_date']) : null;
        $departureTime = isset($input['departure_time']) ? trim((string)$input['departure_time']) : null;

        $service = new BestTimeToRideService();
        $result = $service->predict($destination, $startingLocation, $travelDate, $departureTime);
        Response::success($result, 'Best-time-to-ride forecast computed');
    }

    public function tripCostPrediction(): void {
        AuthMiddleware::authenticate(false);
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;

        $startingLocation = isset($input['starting_location']) ? trim((string)$input['starting_location']) : '';
        $destination = isset($input['destination']) ? trim((string)$input['destination']) : '';
        $distanceKm = isset($input['distance_km']) && is_numeric($input['distance_km']) ? (float)$input['distance_km'] : 0.0;

        if ($distanceKm <= 0.0 && $startingLocation !== '' && $destination !== '') {
            $geo = new \RouteMate\Services\GeocodingService();
            $oGeo = $geo->geocode($startingLocation);
            $dGeo = $geo->geocode($destination);
            if (!$oGeo || !$dGeo) {
                Response::error('Could not geocode starting location or destination', 400);
            }
            $r = (new \RouteMate\Services\RoutingService())->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
            if (!$r || empty($r['routes'][0]['distance_km'])) {
                Response::error("No driving road route found between {$startingLocation} and {$destination}", 404);
            }
            $distanceKm = (float)$r['routes'][0]['distance_km'];
        }
        if ($distanceKm <= 0.0) {
            Response::error('Valid distance or starting location and destination are required', 422);
        }

        if (isset($input['mileage_kmpl']) || isset($input['travel_days']) || isset($input['accommodation_budget'])) {
            $days = max(1, (int)($input['travel_days'] ?? 1));
            $mileage = max(5.0, (float)($input['mileage_kmpl'] ?? 35.0));
            $fuelPrice = max(50.0, (float)($input['fuel_price'] ?? 103.0));
            $riders = max(1, (int)($input['rider_count'] ?? 1));
            $stayBudget = max(0.0, (float)($input['accommodation_budget'] ?? 0.0));
            $foodBudget = max(0.0, (float)($input['food_budget'] ?? 0.0));
            $otherExpenses = max(0.0, (float)($input['other_expenses'] ?? 0.0));

            $fuelLiters = round($distanceKm / $mileage, 2);
            $fuelCost = round($fuelLiters * $fuelPrice * $riders, 0);
            $totalCost = round($fuelCost + $stayBudget + $foodBudget + $otherExpenses, 0);
            $perDay = round($totalCost / $days, 0);
            $perRider = round($totalCost / $riders, 0);

            Response::success([
                'distance_km' => round($distanceKm, 1),
                'motorcycle_cc' => (int)($input['motorcycle_cc'] ?? 350),
                'estimated_mileage_kmpl' => $mileage,
                'fuel_liters_required' => $fuelLiters,
                'rider_count' => $riders,
                'estimated_days' => $days,
                'fuel_cost' => $fuelCost,
                'toll_cost' => 0,
                'food_cost' => round($foodBudget, 0),
                'accommodation_cost' => round($stayBudget, 0),
                'other_cost' => round($otherExpenses, 0),
                'total_estimated_cost' => $totalCost,
                'per_day_cost' => $perDay,
                'cost_per_rider' => $perRider,
                'confidence_note' => 'Fuel calculated from OSRM route distance, mileage, and fuel price; food, stay, and other costs reflect your entered budgets.'
            ], 'Trip cost prediction computed');
        }

        $cc = isset($input['motorcycle_cc']) && is_numeric($input['motorcycle_cc']) ? (int)$input['motorcycle_cc'] : 350;
        $riders = isset($input['rider_count']) && is_numeric($input['rider_count']) ? (int)$input['rider_count'] : 2;
        $teamId = isset($input['team_id']) && is_numeric($input['team_id']) ? (int)$input['team_id'] : null;
        $fuelPrice = isset($input['fuel_price']) && is_numeric($input['fuel_price']) ? (float)$input['fuel_price'] : 103.0;

        $service = new TripCostPredictionService();
        $result = $service->predict($distanceKm, $cc, $riders, $teamId, $fuelPrice);
        Response::success($result, 'Trip cost prediction computed');
    }

    public function ridingBehaviourScore(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $tripId = isset($input['trip_id']) && is_numeric($input['trip_id']) ? (int)$input['trip_id'] : null;

        $service = new RidingBehaviourService();
        $result = $service->analyzeAndStore($userId, $tripId);
        Response::success($result, 'Riding behaviour score analyzed');
    }

    public function safetyAdvisor(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $start = trim((string)($input['starting_location'] ?? ''));
        $dest = trim((string)($input['destination'] ?? ''));
        $travelDate = trim((string)($input['travel_date'] ?? ''));
        if ($dest === '') {
            Response::error('Destination is required', 422);
        }

        $db = Database::getConnection();
        $destStmt = $db->prepare('SELECT name, altitude_meters, difficulty FROM popular_destinations WHERE LOWER(name) LIKE :q LIMIT 1');
        $destStmt->execute(['q' => '%' . strtolower($dest) . '%']);
        $destRow = $destStmt->fetch(PDO::FETCH_ASSOC);

        $profStmt = $db->prepare('SELECT riding_experience, motorcycle_brand_model FROM rider_profiles WHERE user_id = :uid LIMIT 1');
        $profStmt->execute(['uid' => $userId]);
        $prof = $profStmt->fetch(PDO::FETCH_ASSOC) ?: [];

        $geo = new \RouteMate\Services\GeocodingService();
        $dGeo = $geo->geocode($dest);
        $oGeo = $start !== '' ? $geo->geocode($start) : null;

        $distanceKm = null;
        $durationFormatted = null;
        if ($oGeo && $dGeo) {
            $r = (new \RouteMate\Services\RoutingService())->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
            if ($r && !empty($r['routes'][0])) {
                $distanceKm = (float)$r['routes'][0]['distance_km'];
                $durationFormatted = (string)$r['routes'][0]['duration_formatted'];
            }
        }

        $weatherService = new \RouteMate\Services\WeatherService();
        $destWeather = $dGeo ? $weatherService->getWeather((float)$dGeo['lat'], (float)$dGeo['lon'], $travelDate !== '' ? $travelDate : null) : null;
        $originWeather = ($oGeo && $destWeather) ? ($weatherService->getWeather((float)$oGeo['lat'], (float)$oGeo['lon'], $travelDate !== '' ? $travelDate : null) ?? $destWeather) : $destWeather;

        $weatherWarnings = [];
        $gear = ['ECE/DOT full-face helmet, CE-armored riding jacket, gloves, and touring boots'];
        $concernScore = 0;
        $reasons = [];

        if ($destWeather) {
            $analysis = (new \RouteMate\Services\WeatherAnalysisEngine())->analyze($originWeather ?? $destWeather, $destWeather);
            foreach (($analysis['warnings'] ?? []) as $w) {
                $weatherWarnings[] = ($w['title'] ?? 'Warning') . ': ' . ($w['description'] ?? '');
                $concernScore += (($w['severity'] ?? '') === 'high') ? 2 : 1;
            }
            foreach (($analysis['gear_advice'] ?? []) as $g) {
                $gear[] = $g;
            }
            $weatherSummary = ($destWeather['condition'] ?? 'Clear') . ', ' . ($destWeather['temperature'] ?? '--') . '°C, wind ' . ($destWeather['wind_speed_kmh'] ?? '--') . ' km/h';
        } else {
            $weatherSummary = 'Live Open-Meteo weather unavailable for this destination.';
            $reasons[] = 'Live weather data could not be retrieved.';
        }

        $altitude = (int)($destRow['altitude_meters'] ?? 0);
        if ($altitude >= 2500) {
            $concernScore += 2;
            $reasons[] = "High-altitude destination ({$altitude} m)";
        }
        if ($distanceKm !== null && $distanceKm >= 350) {
            $concernScore += 1;
            $reasons[] = "Long riding distance ({$distanceKm} km)";
        }

        $concernLevel = $concernScore >= 3 ? 'High Concern' : ($concernScore >= 1 ? 'Moderate Concern' : 'Low Concern');
        if (empty($reasons)) {
            $reasons[] = empty($weatherWarnings) ? 'Forecast weather and route parameters show normal touring conditions.' : 'Weather advisories detected along the destination.';
        }

        $mountainPrecautions = $altitude >= 2000
            ? ["Acclimatize gradually above 2,500 m; carry ORS and thermal layers.", 'Use engine braking on steep downhill descents to avoid brake fade.']
            : ['Keep left on blind curves and use engine braking on ghat hairpins.'];

        $highwayRecs = [
            'Maintain a 3–4 second following distance behind heavy highway vehicles.',
            'Avoid riding unlit highway sections after dusk.'
        ];

        $breakIntervals = ($distanceKm !== null && $distanceKm > 250)
            ? '15-minute hydration & bike check break every 100–120 km.'
            : 'Take a 10-minute rest break midway.';

        $emergencyPrep = [
            'Save emergency contacts in RouteMate Emergency SOS before departure.',
            'Carry DL, RC, Insurance, first-aid kit, and a charged power bank.'
        ];

        $summaryText = "Route safety assessed as {$concernLevel} for " . ($destRow['name'] ?? $dest) .
            ($distanceKm !== null ? " ({$distanceKm} km, {$durationFormatted})" : '') .
            (!empty($prof['riding_experience']) ? " for a {$prof['riding_experience']} rider" : '') . '.';

        // Optional Gemini enrichment if key configured
        $llm = new \RouteMate\Services\LlmService();
        if ($llm->isAvailable()) {
            $aiNote = $llm->generateResponse("Give a 2-sentence safety summary for {$summaryText} Weather: {$weatherSummary}.", ['destination' => $dest]);
            if ($aiNote) {
                $summaryText .= ' ' . trim($aiNote);
            }
        }

        Response::success([
            'destination' => $destRow['name'] ?? $dest,
            'starting_location' => $start !== '' ? $start : null,
            'concern_level' => $concernLevel,
            'concern_reason' => implode(' • ', $reasons),
            'route_safety_summary' => $summaryText,
            'weather_summary' => $weatherSummary,
            'distance_km' => $distanceKm,
            'duration_formatted' => $durationFormatted,
            'altitude_meters' => $altitude,
            'weather_warnings' => $weatherWarnings,
            'mountain_precautions' => $mountainPrecautions,
            'highway_recommendations' => $highwayRecs,
            'protective_equipment' => array_values(array_unique($gear)),
            'break_intervals' => $breakIntervals,
            'emergency_preparation' => $emergencyPrep,
            'disclaimer' => 'Based on Open-Meteo, OSRM, and destination metadata. Does not claim unverified live traffic or road-closure detection.'
        ], 'Rider safety advice generated');
    }

    public function weatherAwarePlanning(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $start = trim((string)($input['starting_location'] ?? ''));
        $dest = trim((string)($input['destination'] ?? ''));
        $travelDate = trim((string)($input['travel_date'] ?? ''));

        if ($start === '' || $dest === '') {
            Response::error('Starting location and destination are required', 422);
        }

        $geo = new \RouteMate\Services\GeocodingService();
        $oGeo = $geo->geocode($start);
        $dGeo = $geo->geocode($dest);
        if (!$oGeo || !$dGeo) {
            Response::error('Could not locate starting location or destination', 400);
        }

        $routing = (new \RouteMate\Services\RoutingService())->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
        if (!$routing || empty($routing['routes'][0])) {
            Response::error("No driving road route found between {$start} and {$dest}", 404);
        }
        $primary = $routing['routes'][0];
        $coords = $primary['coordinates'] ?? [];
        $midIdx = count($coords) > 2 ? (int)floor(count($coords) / 2) : -1;
        $midLat = $midIdx >= 0 ? (float)$coords[$midIdx][1] : ((float)$oGeo['lat'] + (float)$dGeo['lat']) / 2.0;
        $midLon = $midIdx >= 0 ? (float)$coords[$midIdx][0] : ((float)$oGeo['lon'] + (float)$dGeo['lon']) / 2.0;

        $ws = new \RouteMate\Services\WeatherService();
        $wOrigin = $ws->getWeather((float)$oGeo['lat'], (float)$oGeo['lon'], $travelDate !== '' ? $travelDate : null);
        $wMid = $ws->getWeather($midLat, $midLon, $travelDate !== '' ? $travelDate : null);
        $wDest = $ws->getWeather((float)$dGeo['lat'], (float)$dGeo['lon'], $travelDate !== '' ? $travelDate : null);

        $sections = [];
        $maxRain = 0;
        $maxWind = 0.0;
        foreach ([['Origin (' . $start . ')', $wOrigin], ['Mid-Route', $wMid], ['Destination (' . $dest . ')', $wDest]] as [$label, $w]) {
            if ($w) {
                $rainP = (int)($w['daily_forecast']['rain_probability'] ?? 0);
                $wind = (float)($w['wind_speed_kmh'] ?? 0);
                $maxRain = max($maxRain, $rainP);
                $maxWind = max($maxWind, $wind);
                $sections[] = [
                    'section' => $label,
                    'condition' => $w['condition'] ?? 'Clear',
                    'temperature_c' => $w['temperature'] ?? null,
                    'rain_probability_pct' => $rainP,
                    'wind_speed_kmh' => $wind
                ];
            } else {
                $sections[] = [
                    'section' => $label,
                    'condition' => 'Forecast unavailable',
                    'temperature_c' => null,
                    'rain_probability_pct' => null,
                    'wind_speed_kmh' => null
                ];
            }
        }

        $weatherRisk = ($maxRain >= 70 || $maxWind >= 40) ? 'Severe Weather Warning' : (($maxRain >= 40 || $maxWind >= 25) ? 'Moderate Rain/Wind Risk' : 'Favorable');
        $postponeRecommended = ($maxRain >= 80 || $maxWind >= 45);
        $departureAdvice = $postponeRecommended
            ? 'Severe forecast conditions detected along the route. Consider postponing the trip until weather clears.'
            : ($maxRain >= 40
                ? 'Rain forecast along route: carry waterproof liners, watch for slippery tarmac, and consider departing earlier.'
                : 'Weather conditions along origin, midpoint, and destination look favorable for riding.');

        // Separate Rider Reliability indicator (based strictly on verified completed/approved team participation)
        $db = Database::getConnection();
        $relStmt = $db->prepare('SELECT COUNT(*) FROM team_members WHERE user_id = :uid AND status = "approved"');
        $relStmt->execute(['uid' => $userId]);
        $approvedTrips = (int)$relStmt->fetchColumn();
        $reliabilityLabel = $approvedTrips >= 3 ? "Established ({$approvedTrips} verified group trips)" : ($approvedTrips >= 1 ? "Active ({$approvedTrips} group trip)" : 'New Rider (no completed group trip history yet)');

        Response::success([
            'starting_location' => $start,
            'destination' => $dest,
            'distance_km' => (float)$primary['distance_km'],
            'duration_formatted' => (string)$primary['duration_formatted'],
            'weather_risk' => $weatherRisk,
            'postpone_recommended' => $postponeRecommended,
            'departure_advice' => $departureAdvice,
            'route_weather_sections' => $sections,
            'rider_reliability' => $reliabilityLabel
        ], 'Weather-aware route plan generated');
    }

    public function smartRestStops(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $tripId = isset($input['trip_id']) && is_numeric($input['trip_id']) ? (int)$input['trip_id'] : null;
        $start = trim((string)($input['starting_location'] ?? ''));
        $dest = trim((string)($input['destination'] ?? ''));

        $db = Database::getConnection();

        // If trip_id is provided, verify membership and inherit start/dest if omitted
        $selectedStops = [];
        if ($tripId !== null && $tripId > 0) {
            $memCheck = $db->prepare('SELECT id FROM team_members WHERE team_id = :tid AND user_id = :uid AND status = "approved" LIMIT 1');
            $memCheck->execute(['tid' => $tripId, 'uid' => $userId]);
            $leadCheck = $db->prepare('SELECT starting_point, destination, leader_id FROM teams WHERE id = :tid LIMIT 1');
            $leadCheck->execute(['tid' => $tripId]);
            $teamRow = $leadCheck->fetch(PDO::FETCH_ASSOC);

            if (!$memCheck->fetch() && (!$teamRow || (int)$teamRow['leader_id'] !== $userId)) {
                Response::error('Unauthorized: Only members of this trip can view synchronized rest stops.', 403);
            }
            if ($teamRow) {
                if ($start === '') $start = (string)($teamRow['starting_point'] ?? '');
                if ($dest === '') $dest = (string)($teamRow['destination'] ?? '');
            }

            $sStmt = $db->prepare('
                SELECT r.*, u.full_name AS selected_by_name
                FROM trip_rest_stops r
                JOIN users u ON u.id = r.selected_by
                WHERE r.trip_id = :tid
                ORDER BY r.updated_at DESC
            ');
            $sStmt->execute(['tid' => $tripId]);
            $selectedStops = $sStmt->fetchAll(PDO::FETCH_ASSOC);
        }

        $suggestions = [];
        $distanceKm = null;
        $durationFormatted = null;

        if ($start !== '' && $dest !== '') {
            $geo = new \RouteMate\Services\GeocodingService();
            $oGeo = $geo->geocode($start);
            $dGeo = $geo->geocode($dest);
            if ($oGeo && $dGeo) {
                $routing = (new \RouteMate\Services\RoutingService())->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
                if ($routing && !empty($routing['routes'][0])) {
                    $primary = $routing['routes'][0];
                    $distanceKm = (float)$primary['distance_km'];
                    $durationFormatted = (string)$primary['duration_formatted'];
                    $coords = $primary['coordinates'] ?? [];

                    $corridor = (new \RouteMate\Services\RouteAttractionDiscoveryEngine())->discoverCorridorAttractions(
                        $start, (float)$oGeo['lat'], (float)$oGeo['lon'],
                        $dest, (float)$dGeo['lat'], (float)$dGeo['lon'],
                        $coords, $distanceKm
                    );
                    $seen = [];
                    foreach (['stops', 'attractions', 'places'] as $key) {
                        if (!empty($corridor[$key]) && is_array($corridor[$key])) {
                            foreach ($corridor[$key] as $p) {
                                $name = trim((string)($p['name'] ?? ''));
                                if ($name === '' || isset($seen[strtolower($name)])) continue;
                                $seen[strtolower($name)] = true;
                                $suggestions[] = [
                                    'place_name' => $name,
                                    'place_type' => (string)($p['category'] ?? 'Rest & Fuel Stop'),
                                    'latitude' => isset($p['lat']) ? (float)$p['lat'] : (isset($p['latitude']) ? (float)$p['latitude'] : null),
                                    'longitude' => isset($p['lon']) ? (float)$p['lon'] : (isset($p['longitude']) ? (float)$p['longitude'] : null),
                                    'distance_from_route' => (string)($p['distance_from_start'] ?? 'Along corridor'),
                                    'detour_km' => isset($p['detour_km']) ? (float)$p['detour_km'] : null,
                                    'estimated_arrival' => (string)($p['estimated_time'] ?? 'Mid-journey'),
                                    'reason' => $distanceKm >= 200 ? 'Recommended hydration, fuel & stretch interval' : 'Convenient highway stop'
                                ];
                            }
                        }
                    }
                }
            }
        }

        Response::success([
            'trip_id' => $tripId,
            'starting_location' => $start,
            'destination' => $dest,
            'distance_km' => $distanceKm,
            'duration_formatted' => $durationFormatted,
            'suggestions' => array_slice($suggestions, 0, 10),
            'synchronized_stops' => $selectedStops
        ], 'Smart rest-stop suggestions retrieved');
    }

    public function selectRestStop(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;

        $tripId = (int)($input['trip_id'] ?? 0);
        $placeName = trim((string)($input['place_name'] ?? ''));
        if ($tripId <= 0 || $placeName === '') {
            Response::error('Valid trip_id and place_name are required', 422);
        }

        $db = Database::getConnection();
        $memCheck = $db->prepare('SELECT id FROM team_members WHERE team_id = :tid AND user_id = :uid AND status = "approved" LIMIT 1');
        $memCheck->execute(['tid' => $tripId, 'uid' => $userId]);
        $leadCheck = $db->prepare('SELECT leader_id FROM teams WHERE id = :tid LIMIT 1');
        $leadCheck->execute(['tid' => $tripId]);
        $teamRow = $leadCheck->fetch(PDO::FETCH_ASSOC);

        if (!$memCheck->fetch() && (!$teamRow || (int)$teamRow['leader_id'] !== $userId)) {
            Response::error('Unauthorized: Only active members of this trip can select a rest stop.', 403);
        }

        $stmt = $db->prepare('
            INSERT INTO trip_rest_stops (trip_id, selected_by, place_name, place_type, latitude, longitude, distance_from_route, detour_km, estimated_arrival, reason, status)
            VALUES (:tid, :uid, :pname, :ptype, :lat, :lon, :dfr, :detour, :eta, :reason, "suggested")
            ON DUPLICATE KEY UPDATE
                selected_by = VALUES(selected_by),
                place_type = VALUES(place_type),
                latitude = VALUES(latitude),
                longitude = VALUES(longitude),
                distance_from_route = VALUES(distance_from_route),
                detour_km = VALUES(detour_km),
                estimated_arrival = VALUES(estimated_arrival),
                reason = VALUES(reason),
                status = "suggested"
        ');
        $stmt->execute([
            'tid' => $tripId,
            'uid' => $userId,
            'pname' => $placeName,
            'ptype' => trim((string)($input['place_type'] ?? 'Rest Stop')),
            'lat' => isset($input['latitude']) && is_numeric($input['latitude']) ? (float)$input['latitude'] : null,
            'lon' => isset($input['longitude']) && is_numeric($input['longitude']) ? (float)$input['longitude'] : null,
            'dfr' => trim((string)($input['distance_from_route'] ?? '')),
            'detour' => isset($input['detour_km']) && is_numeric($input['detour_km']) ? (float)$input['detour_km'] : null,
            'eta' => trim((string)($input['estimated_arrival'] ?? '')),
            'reason' => trim((string)($input['reason'] ?? 'Selected for group break'))
        ]);

        Response::success(['trip_id' => $tripId, 'place_name' => $placeName, 'status' => 'suggested'], 'Rest stop synchronized with trip members');
    }

    public function respondRestStop(int $stopId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_POST;
        $decision = strtolower(trim((string)($input['decision'] ?? 'confirmed')));
        if (!in_array($decision, ['confirmed', 'declined'], true)) {
            Response::error('Decision must be confirmed or declined', 422);
        }

        $db = Database::getConnection();
        $rowStmt = $db->prepare('SELECT id, trip_id, confirmed_by_json FROM trip_rest_stops WHERE id = :id LIMIT 1');
        $rowStmt->execute(['id' => $stopId]);
        $stop = $rowStmt->fetch(PDO::FETCH_ASSOC);
        if (!$stop) {
            Response::error('Rest stop not found', 404);
        }

        $tripId = (int)$stop['trip_id'];
        $memCheck = $db->prepare('SELECT id FROM team_members WHERE team_id = :tid AND user_id = :uid AND status = "approved" LIMIT 1');
        $memCheck->execute(['tid' => $tripId, 'uid' => $userId]);
        if (!$memCheck->fetch()) {
            Response::error('Unauthorized: Only members of this trip can respond.', 403);
        }

        $confirmedBy = json_decode((string)($stop['confirmed_by_json'] ?? '[]'), true) ?: [];
        if ($decision === 'confirmed' && !in_array($userId, $confirmedBy, true)) {
            $confirmedBy[] = $userId;
        }

        $upd = $db->prepare('UPDATE trip_rest_stops SET status = :st, confirmed_by_json = :cb WHERE id = :id');
        $upd->execute(['st' => $decision, 'cb' => json_encode($confirmedBy), 'id' => $stopId]);

        Response::success(['id' => $stopId, 'status' => $decision], "Rest stop marked as {$decision}");
    }

    public function riderTrustScore(int $targetUserId): void {
        AuthMiddleware::authenticate(false);
        $service = new TrustAndSafetyService();
        $result = $service->getRiderTrustProfile($targetUserId);
        Response::success($result, 'Rider trust profile computed');
    }

    public function moderationDashboard(): void {
        $user = AuthMiddleware::authenticate(false);
        $isAdmin = (($user['role'] ?? '') === 'admin');
        $service = new TrustAndSafetyService();
        $result = $service->runModerationScan($isAdmin);
        Response::success($result, 'Trust & spam moderation scan completed');
    }

    public function moderationReviewDecision(): void {
        $user = AuthMiddleware::authenticate(false);
        if (($user['role'] ?? '') !== 'admin') {
            Response::error('Admin permission required to approve or reject flagged reviews', 403);
        }
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $reviewId = (int)($input['review_id'] ?? 0);
        $decision = strtolower(trim((string)($input['decision'] ?? 'approve')));
        if ($reviewId <= 0 || !in_array($decision, ['approve', 'reject'], true)) {
            Response::error('Valid review_id and decision (approve/reject) required', 422);
        }

        $ok = (new TrustAndSafetyService())->reviewAction($reviewId, $decision);
        Response::success(['review_id' => $reviewId, 'decision' => $decision, 'updated' => $ok], 'Review moderation decision saved');
    }

    public function moderationProfileDecision(): void {
        $user = AuthMiddleware::authenticate(false);
        if (($user['role'] ?? '') !== 'admin') {
            Response::error('Admin permission required to review flagged profiles', 403);
        }
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $flagId = (int)($input['flag_id'] ?? 0);
        $decision = strtolower(trim((string)($input['decision'] ?? 'dismiss')));
        if ($flagId <= 0 || !in_array($decision, ['approve', 'dismiss'], true)) {
            Response::error('Valid flag_id and decision (approve/dismiss) required', 422);
        }

        $ok = (new TrustAndSafetyService())->profileAction($flagId, $decision, (int)$user['id']);
        Response::success(['flag_id' => $flagId, 'decision' => $decision, 'updated' => $ok], 'Profile moderation decision saved');
    }
}

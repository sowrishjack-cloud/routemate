<?php
declare(strict_types=1);

namespace RouteMate\Services;

class QueryIntentParser {
    /**
     * Parse natural-language queries into structured intents & parameters
     */
    public function parse(string $query, array $context = []): array {
        $q = trim(strtolower($query));

        $intent = 'GENERAL';
        $confidence = 0.5;
        $extracted = [
            'origin' => $context['origin'] ?? null,
            'destination' => $context['destination'] ?? null,
            'budget' => $context['budget'] ?? null,
            'days' => $context['days'] ?? null,
            'riders' => $context['riders'] ?? 1,
            'bike_model' => $context['bike_model'] ?? null,
            'bike_mileage' => $context['bike_mileage'] ?? null,
            'distance_km' => $context['distance_km'] ?? null,
            'season' => null,
            'category_filter' => null
        ];

        // 1. Detect Intent via Priority-Ordered Rules

        // 1.1 Distance & Navigation Calculation (e.g. "What is the distance from my current location to Bangalore?", "Distance between Chennai and Ooty", "How far is Bangalore?")
        if (
            preg_match('/\b(?:what\s+(?:is|s)\s+the\s+)?distance\s+(?:from|between|to)\b/i', $q) ||
            preg_match('/\bhow\s+far\s+(?:is|to)\b/i', $q) ||
            preg_match('/\bhow\s+many\s+(?:km|kilometers|kms)\b/i', $q) ||
            preg_match('/\b(?:driving|riding|road)\s+distance\b/i', $q) ||
            preg_match('/\bdistance\s+calculation\b/i', $q)
        ) {
            $intent = 'DISTANCE_CALCULATION';
            $confidence = 0.96;
        }
        // 1.2 Fuel Math & Calculation (e.g. "How much fuel do I need for 600 km with 30 km/litre mileage?", "What about fuel?", "How much petrol...")
        elseif (
            preg_match('/\b(?:what\s+about\s+fuel|what\s+about\s+petrol|fuel\s+needed|fuel\s+required|fuel\s+math|fuel\s+cost|fuel\s+expense|fuel\s+calculation|how\s+much\s+(?:fuel|petrol))\b/i', $q) ||
            preg_match('/\b(?:fuel|petrol)\s+consumption\b/i', $q) ||
            (preg_match('/\b(fuel|petrol|mileage)\b/i', $q) && preg_match('/\b(km|kilometer|kilometers|kmpl|km\/l|litre|liter|litres|liters)\b/i', $q)) ||
            preg_match('/^what\s+about\s+fuel\??$/i', $q)
        ) {
            $intent = 'FUEL_CALCULATION';
            $confidence = 0.96;
        }
        // 1.3 Find Partners / Rider Discovery (e.g. "Suggest the best riders", "Recommend riders", "Find riders going to Ooty")
        elseif (
            preg_match('/\b(?:suggest|recommend|find|show|get|search|list)\s+(?:the\s+)?(?:best\s+|top\s+|available\s+)?(?:riders?|partners?|riding\s+partners?|buddies|bikers?)\b/i', $q) ||
            preg_match('/\b(?:best\s+riders?|top\s+riders?|available\s+riders?|suggest\s+riders?|recommend\s+riders?)\b/i', $q) ||
            preg_match('/\b(ride\s+partner|riding\s+partner|riding\s+buddies|find\s+riders?|looking\s+for\s+(?:a\s+)?partner|companion|connect\s+with\s+riders?|join\s+(?:a\s+)?team|partner\s+to)\b/i', $q)
        ) {
            $intent = 'FIND_PARTNERS';
            $confidence = 0.95;
        }
        // 1.4 Places On The Way
        elseif (
            preg_match('/\b(places?\s+(?:to\s+visit\s+)?(?:on|along)\s+the\s+(?:way|route|journey|highway))\b/i', $q) ||
            preg_match('/\b(attractions?\s+(?:on|along)\s+the\s+(?:way|route|journey))\b/i', $q) ||
            preg_match('/\b(stops?\s+(?:along|on)\s+the\s+(?:way|route))\b/i', $q) ||
            preg_match('/\b(what\s+places\s+can\s+i\s+visit\s+along\s+the\s+way)\b/i', $q) ||
            preg_match('/\b(suggest\s+places\s+on\s+the\s+way)\b/i', $q) ||
            preg_match('/\b(viewpoints?\s+on\s+the\s+way)\b/i', $q) ||
            preg_match('/\b(places?\s+between)\b/i', $q)
        ) {
            $intent = 'PLACES_ON_THE_WAY';
            $confidence = 0.95;
        }
        // 1.5 Follow-up Days
        elseif (
            preg_match('/^(?:make\s+it|change\s+to|extend\s+to|plan\s+for)?\s*(\d+)\s*(?:days?|nights?)\s*$/i', $q) ||
            preg_match('/\b(make\s+it\s+\d+\s+days?)\b/i', $q)
        ) {
            $intent = 'FOLLOW_UP_DAYS';
            $confidence = 0.95;
        }
        // 1.6 Follow-up Budget
        elseif (
            preg_match('/\b(reduce\s+(?:the\s+)?budget|lower\s+(?:the\s+)?budget|decrease\s+(?:the\s+)?budget|cheaper|more\s+affordable)\b/i', $q) ||
            preg_match('/\b(increase\s+(?:the\s+)?budget|higher\s+budget)\b/i', $q)
        ) {
            $intent = 'FOLLOW_UP_BUDGET';
            $confidence = 0.95;
        }
        // 1.7 Solo Rider Safety
        elseif (
            preg_match('/\b(safe(?:ty)?\s+for\s+(?:a\s+)?solo\s+rider|is\s+it\s+safe\s+for\s+solo|solo\s+safety|night\s+riding\s+safe)\b/i', $q) ||
            preg_match('/\b(is\s+this\s+route\s+safe(?:\s+for\s+a\s+solo\s+rider)?)\b/i', $q)
        ) {
            $intent = 'SOLO_SAFETY';
            $confidence = 0.95;
        }
        // 1.8 Documents & Permits
        elseif (
            preg_match('/\b(documents?|permits?|ilp|inner\s+line\s+permit|pap|green\s+tax|id\s+proof)\b/i', $q)
        ) {
            $intent = 'DOCUMENTS_AND_PERMITS';
            $confidence = 0.95;
        }
        // 1.9 Safety Checklist
        elseif (
            preg_match('/\b(checklist|check\s+before|inspection|t-clocs|maintenance\s+check|pre-ride(?:\s+safety)?(?:\s+inspection)?(?:\s+checklist)?)\b/i', $q)
        ) {
            $intent = 'SAFETY_CHECKLIST';
            $confidence = 0.95;
        }
        // 1.10 Packing Tips
        elseif (
            preg_match('/\b(packing\s+suggestions?|what\s+to\s+pack|luggage|saddlebags?|clothing|what\s+should\s+i\s+carry)\b/i', $q)
        ) {
            $intent = 'PACKING_TIPS';
            $confidence = 0.92;
        }
        // 1.11 Motorcycle Maintenance & Specs
        elseif (
            preg_match('/\b(?:chain\s+(?:lube|lubricat\w*|clean\w*|slack|tension|maintenance)|(?:clean\w*|lube|lubricat\w*)\s+(?:and\s+)?(?:lube\s+)?chain|tire\s+pressure|tyre\s+pressure|engine\s+oil|oil\s+change|coolant|brake\s+fluid|brake\s+pads?|air\s+filter|spark\s+plug|battery\s+maintenance|puncture\s+(?:kit|repair|fix)|tubeless\s+puncture|flat\s+tire)\b/i', $q) ||
            (preg_match('/\b(chain|chains)\b/i', $q) && preg_match('/\b(clean|lube|lubricat\w*|slack|tighten|tension|spray|maintain|maintenance|grunge)\b/i', $q)) ||
            (preg_match('/\b(puncture|flat\s+tire)\b/i', $q) && preg_match('/\b(repair|fix|plug|kit|highway|tubeless|how\s+to)\b/i', $q))
        ) {
            $intent = 'MOTORCYCLE_MAINTENANCE';
            $confidence = 0.95;
        }
        // 1.12 How to Connect
        elseif (
            preg_match('/\b(how\s+to\s+connect|explain\s+how\s+to\s+connect|how\s+(?:does\s+)?rider\s+connect\s+works?)\b/i', $q)
        ) {
            $intent = 'HOW_TO_CONNECT';
            $confidence = 0.92;
        }
        // 1.13 Seasonal Recommendations (e.g. "Best places to visit this winter", "winter destinations", "summer rides", "Is Coorg good in monsoon?")
        elseif (
            preg_match('/\bbest\s+places?\s+to\s+(?:visit|travel|ride|go|tour)\s+(?:this|in)?\s*(winter|summer|monsoon|autumn|spring|season)?\b/i', $q) ||
            preg_match('/\b(winter|summer|monsoon|autumn|spring)\s+(?:destinations?|rides?|trips?|places?|touring|travel)\b/i', $q) ||
            preg_match('/\b(?:best\s+places?\s+to\s+(?:travel|visit)\s+this\s+season|where\s+to\s+ride\s+this\s+season|season(?:al)?\s+(?:travel|destinations?|rides?|recommendations?))\b/i', $q) ||
            preg_match('/\b(best\s+time\s+to\s+visit)\b/i', $q) ||
            preg_match('/\b(?:is|are)\s+([a-zA-Z\s]+?)\s+(?:good|safe|advisable|open|worth(?:\s+visiting)?)\s+in\s+(monsoon|winter|summer|autumn|spring)\b/i', $q) ||
            preg_match('/\b([a-zA-Z\s]+?)\s+good\s+in\s+(monsoon|winter|summer|autumn|spring)\b/i', $q)
        ) {
            $intent = 'SEASONAL_RECOMMENDATIONS';
            $confidence = 0.95;
            if (preg_match('/\b(winter|summer|monsoon|autumn|spring)\b/i', $q, $sMatch)) {
                $extracted['season'] = strtolower($sMatch[1]);
            }
        }
        // 1.14 Bike Recommendation (e.g. "Suggest a good bike for ghats", "which bike is best for ladakh")
        elseif (
            preg_match('/\b(?:best|which|suggest|good|recommended|suitable)\s+(?:a\s+)?(?:good\s+)?(?:bike|motorcycle)\b/i', $q) ||
            preg_match('/\b(bike\s+suggestion|bike\s+recommendation|motorcycle\s+recommendation)\b/i', $q)
        ) {
            $intent = 'BIKE_RECOMMENDATION';
            $confidence = 0.92;
        }
        // 1.15 Weather Checking
        elseif (
            preg_match('/\b(will\s+it\s+rain|weather|rain\s+forecast|rain\s+probability|temperature|forecast|climate|wind\s+speed|is\s+it\s+raining|raining)\b/i', $q)
        ) {
            $intent = 'CHECK_WEATHER';
            $confidence = 0.95;
        }
        // 1.16 Nearby Places / Amenities
        elseif (
            preg_match('/\b(hotels?|resorts?|homestays?|stays?|lodges?|lodging|hospitals?|clinics?|doctors?|pharmac(?:y|ies)|puncture\s+shops?|fuel\s+stations?|petrol\s+pumps?|restaurants?|dhabas?|mechanics?)\s+(?:in|near|at|around)\b/i', $q) ||
            preg_match('/\b(?:find|search|suggest|show|locate)\s+(?:a\s+)?(hotels?|resorts?|hospitals?|clinics?|petrol\s+pumps?|stays?|restaurants?)\b/i', $q) ||
            preg_match('/\b(hospitals?|petrol\s+pumps?|mechanics?|puncture\s+shops?)\s+near\s+me\b/i', $q)
        ) {
            $intent = 'NEARBY_PLACES';
            $confidence = 0.92;
        }
        // 1.17 Budget & Expense Calculation
        elseif (
            preg_match('/\b(calculate\s+budget|trip\s+budget|budget\s+for\s+(?:a\s+)?[a-zA-Z\s]+trip|budget\s+calculation|split\s+budget|split\s+expense|how\s+much\s+(?:budget|expense|cost))\b/i', $q)
        ) {
            $intent = 'CALCULATE_BUDGET';
            $confidence = 0.95;
        }
        // 1.18 Route Amenities
        elseif (
            preg_match('/\b(petrol\s+stations?|fuel\s+pumps?|petrol\s+pumps?|gas\s+stations?|repair\s+shops?|puncture\s+shops?|food\s+stops?)\b/i', $q)
        ) {
            $intent = 'ROUTE_AMENITIES';
            $confidence = 0.92;
        }
        // 1.19 Structured Trip Planning (varied natural phrases)
        elseif (
            preg_match('/\b(?:plan\s+(?:a\s+)?(?:motorcycle\s+)?trip|itinerary|trip\s+plan|plan\s+ride|plan\s+my\s+trip|tour\s+itinerary)\b/i', $q) ||
            preg_match('/\b(?:i\s+want\s+to\s+visit|help\s+me\s+organize\s+(?:a\s+)?(?:motorcycle\s+)?trip|organize\s+(?:a\s+)?trip|what\s+is\s+the\s+best\s+way\s+to\s+travel\s+to)\b/i', $q) ||
            (preg_match('/\b(chennai|ooty|coorg|munnar|goa|pondicherry|ladakh|spiti|manali|leh|chopta|kedarnath|kaza|sikkim|bangalore|bengaluru)\b/i', $q) && preg_match('/\b(plan|itinerary|tour|days?\s+trip|visit|travel|ride)\b/i', $q))
        ) {
            $intent = 'PLAN_TRIP';
            $confidence = 0.90;
        }
        // 1.20 Recommend Route (Only when explicitly asking for route recommendations/directions, not gear or bike tips)
        elseif (
            !preg_match('/\b(helmet|jacket|gear|gloves?|boots?|tire|tyre|chain|lube|oil|wobble|rain|pack|packing|luggage|phone|camera|intercom|speed\s+limit)\b/i', $q) &&
            (
                preg_match('/\b(?:recommend\s+(?:a\s+)?route|best\s+route|scenic\s+route|fastest\s+route|shortest\s+route|alternative\s+routes?|which\s+route|route\s+options?|directions\s+to|directions\s+from)\b/i', $q) ||
                preg_match('/\broute\s+from\s+[a-zA-Z\s]+\s+to\s+[a-zA-Z\s]+/i', $q)
            )
        ) {
            $intent = 'RECOMMEND_ROUTE';
            $confidence = 0.88;
        }

        // 2. Extract Distance & Mileage Parameters
        if (preg_match('/\b(\d+(?:\.\d+)?)\s*(?:km|kms|kilometer|kilometers)\b/i', $query, $kmMatch)) {
            $extracted['distance_km'] = (float)$kmMatch[1];
        }

        if (preg_match('/\b(\d+(?:\.\d+)?)\s*(?:km\/l|kmpl|km\/litre|km\/liter|km\s+per\s+litre|km\s+per\s+liter)\b/i', $query, $milMatch)) {
            $extracted['bike_mileage'] = (float)$milMatch[1];
        } elseif (preg_match('/\bmileage\s+(?:of\s+)?(\d+(?:\.\d+)?)\b/i', $query, $milMatch)) {
            $extracted['bike_mileage'] = (float)$milMatch[1];
        }

        if (preg_match('/\b(winter|summer|monsoon|autumn|spring)\b/i', $q, $sMatch)) {
            $extracted['season'] = strtolower($sMatch[1]);
        }

        // 3. Extract Origin and Destination
        // Specific Pattern: "distance from my current location to Bangalore"
        if (preg_match('/\b(?:distance\s+)?from\s+(my\s+current\s+location|current\s+location|my\s+location|here|present\s+location)\s+to\s+([a-zA-Z\s]+?)(?:\?|$)/i', $query, $currMatches)) {
            $extracted['origin'] = 'CURRENT_LOCATION';
            $extracted['destination'] = trim($currMatches[2]);
        }
        // "distance to Bangalore"
        elseif (preg_match('/\bdistance\s+to\s+([a-zA-Z\s]+?)(?:\?|$)/i', $query, $toMatches)) {
            $extracted['origin'] = 'CURRENT_LOCATION';
            $extracted['destination'] = trim($toMatches[1]);
        }
        // "from [City] to [City]"
        elseif (preg_match('/\bfrom\s+([a-zA-Z\s]+?)\s+to\s+([a-zA-Z\s]+?)(?:\s+(?:under|for|in|with|on|in\s+\d+|\d+\s+days)|\?|$)/i', $query, $matches)) {
            $oCandidate = trim($matches[1]);
            if (preg_match('/^(my\s+current\s+location|current\s+location|my\s+location|here)$/i', $oCandidate)) {
                $extracted['origin'] = 'CURRENT_LOCATION';
            } else {
                $extracted['origin'] = $oCandidate;
            }
            $extracted['destination'] = trim($matches[2]);
        }
        // "[City] to [City]"
        elseif (preg_match('/([a-zA-Z\s]+?)\s+to\s+([a-zA-Z\s]+?)(?:\s+(?:under|for|in|with|on|trip|route|\d+\s+days)|\?|$)/i', $query, $matches)) {
            $possibleOrigin = trim($matches[1]);
            $possibleDest = trim($matches[2]);
            if (!preg_match('/\b(plan|trip|route|guide|best\s+time|how|ride|drive|travel|go|way|partner|hotel|stay|cost|budget|distance|what)\b/i', $possibleOrigin)) {
                $extracted['origin'] = $possibleOrigin;
                $extracted['destination'] = $possibleDest;
            } else {
                $extracted['destination'] = $possibleDest;
            }
        }

        // Check for "to [Destination]" or "visit [Destination]" or "trip to [Destination]"
        if ($extracted['destination'] === null) {
            if (preg_match('/\b(?:to|visit|heading\s+to|trip\s+to|ride\s+to|for\s+a|in)\s+([a-zA-Z\s]{3,30}?)(?:\s+(?:under|for|in|with|on|\d+\s+days|tomorrow|this\s+week)|\?|$)/i', $query, $dMatches)) {
                $destCandidate = trim($dMatches[1]);
                $cleaned = preg_replace('/\b(best|bike|motorcycle|scenic|fastest|shortest|route|trip|travel|a|the|this|season|my|our)\b/i', '', $destCandidate);
                if (strlen(trim((string)$cleaned)) >= 3) {
                    $extracted['destination'] = trim((string)$cleaned);
                }
            }
        }

        // Clean up common fillers in extracted location names
        foreach (['origin', 'destination'] as $key) {
            if ($extracted[$key] !== null && $extracted[$key] !== 'CURRENT_LOCATION') {
                $cleaned = preg_replace('/\b(best|bike|motorcycle|scenic|fastest|shortest|route|trip|travel|a|the|my|our|hotel|hospital|clinic)\b/i', '', (string)$extracted[$key]);
                $extracted[$key] = trim((string)$cleaned);
                if (strlen((string)$extracted[$key]) < 2) {
                    $extracted[$key] = $context[$key] ?? null;
                }
            }
        }

        // Filter out false destination phrases like "along the way" or "monsoon"
        $invalidDestPhrases = ['along the way', 'along way', 'on the way', 'places', 'visit', 'the way', 'way', 'route', 'this season', 'around', 'ghats', 'hills', 'monsoon', 'winter', 'summer'];
        if ($extracted['destination'] !== null) {
            $destLower = strtolower(trim($extracted['destination']));
            foreach ($invalidDestPhrases as $bad) {
                if ($destLower === $bad || str_starts_with($destLower, $bad)) {
                    $extracted['destination'] = $context['destination'] ?? null;
                    break;
                }
            }
        }

        // Known Indian destinations dictionary match
        if ($extracted['destination'] === null) {
            $knownDestinations = [
                'ladakh', 'leh', 'nubra', 'pangong', 'hanle', 'umling la', 'khardung la',
                'spiti', 'kaza', 'manali', 'atal tunnel', 'jispa', 'keylong', 'tabo', 'chandratal',
                'ooty', 'coonoor', 'kodaikanal', 'munnar', 'coorg', 'wayanad', 'goa',
                'pondicherry', 'araku', 'yelagiri', 'chopta', 'tungnath', 'kedarnath', 'badrinath',
                'rishikesh', 'mussoorie', 'auli', 'srinagar', 'gulmarg', 'sonamarg', 'pahalgam',
                'gurez', 'gangtok', 'nathula', 'gurudongmar', 'tawang', 'shillong', 'cherrapunji',
                'chikmagalur', 'agumbe', 'valparai', 'mahabaleshwar', 'lonavala', 'mumbai', 'bengaluru', 'bangalore', 'chennai', 'delhi', 'jaipur', 'jaisalmer'
            ];
            foreach ($knownDestinations as $kd) {
                if (str_contains($q, $kd)) {
                    $extracted['destination'] = ucwords($kd);
                    break;
                }
            }
        }

        // 4. Extract Budget
        $extractedBudget = null;
        if (preg_match('/(?:under|budget(?:\s+of)?|max(?:\s+of)?|cost(?:\s+of)?|₹|rs\.?|inr)\s*(?:₹|rs\.?|inr)?\s*([0-9]{1,3}(?:,[0-9]{3})*|[0-9]{3,6})\b(?!\s*(?:km|kms|kilometer|kilometers|days?|nights?|riders?|people|bikers?|hrs?|hours?|mins?|minutes?))/i', $query, $bMatches)) {
            $candidate = (float)str_replace(',', '', $bMatches[1]);
            $hasCurrency = (bool)preg_match('/(?:₹|rs\.?|inr)/i', $bMatches[0]);
            if ($candidate >= 500 && ($hasCurrency || $candidate < 1900 || $candidate > 2099)) {
                $extractedBudget = $candidate;
            }
        } elseif (preg_match('/\b([0-9]{1,3}(?:,[0-9]{3})*|[0-9]{3,6})\s*(?:rs|inr|rupees|bucks)\b(?!\s*(?:km|kms|days?|riders?))/i', $query, $bMatches)) {
            $candidate = (float)str_replace(',', '', $bMatches[1]);
            if ($candidate >= 100) {
                $extractedBudget = $candidate;
            }
        }
        if ($extractedBudget !== null) {
            $extracted['budget'] = $extractedBudget;
        }

        // 5. Extract Days / Duration
        if (preg_match('/(\d+)\s*(?:-|–|\s)?\s*(?:day|days|night|nights)/i', $q, $dMatches)) {
            $extracted['days'] = (int)$dMatches[1];
        } elseif (str_contains($q, 'weekend')) {
            $extracted['days'] = 2;
        } elseif (str_contains($q, 'one day') || str_contains($q, 'single day')) {
            $extracted['days'] = 1;
        }

        // 6. Extract Riders
        if (preg_match('/(\d+)\s*(?:rider|riders|person|people|biker|bikers)/i', $q, $rMatches)) {
            $extracted['riders'] = max(1, (int)$rMatches[1]);
        } elseif (str_contains($q, 'solo')) {
            $extracted['riders'] = 1;
        }

        // 7. Extract Popular Bike Models
        $bikes = ['himalayan 450', 'himalayan', 'interceptor', 'hunter 350', 'classic 350', 'meteor 350', 'duke 390', 'duke 250', 'dominar 400', 'dominar', 'adv 390', 'scram 411', 'xpulse 200', 'v-strom 250', 'bmw g310gs', 'triumph 400x', 'super meteor 650'];
        foreach ($bikes as $bike) {
            if (str_contains($q, $bike)) {
                $extracted['bike_model'] = ucwords($bike);
                break;
            }
        }

        // Default origin fallback if destination is known and origin is still null
        if ($extracted['destination'] !== null && $extracted['origin'] === null) {
            $extracted['origin'] = $context['origin'] ?? 'Chennai';
        }

        return [
            'query' => $query,
            'intent' => $intent,
            'confidence' => $confidence,
            'parameters' => $extracted
        ];
    }
}

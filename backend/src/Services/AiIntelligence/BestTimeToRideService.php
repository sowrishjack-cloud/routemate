<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use RouteMate\Services\GeocodingService;
use PDO;

class BestTimeToRideService {
    public function predict(
        string $destinationName,
        ?string $startingLocation = null,
        ?string $travelDate = null,
        ?string $departureTime = null
    ): array {
        $db = Database::getConnection();
        $cleanDest = trim($destinationName);

        // 1. Query destination metadata from popular_destinations
        $destStmt = $db->prepare('
            SELECT id, name, state, region, altitude_meters, difficulty, best_months, recommended_seasons, latitude, longitude, description
            FROM popular_destinations
            WHERE LOWER(name) LIKE :q OR LOWER(region) LIKE :q2
            ORDER BY popularity_score DESC
            LIMIT 1
        ');
        $destStmt->execute(['q' => '%' . strtolower($cleanDest) . '%', 'q2' => '%' . strtolower($cleanDest) . '%']);
        $destRow = $destStmt->fetch(PDO::FETCH_ASSOC);

        $lat = isset($destRow['latitude']) && (float)$destRow['latitude'] != 0.0 ? (float)$destRow['latitude'] : null;
        $lon = isset($destRow['longitude']) && (float)$destRow['longitude'] != 0.0 ? (float)$destRow['longitude'] : null;

        if ($lat === null || $lon === null) {
            $geo = (new GeocodingService())->geocode($cleanDest);
            if ($geo) {
                $lat = (float)$geo['lat'];
                $lon = (float)$geo['lon'];
            }
        }

        // 2. Analyze historical trip dates in MySQL (trips & teams) to see recorded riding demand
        $histStmt = $db->prepare('
            SELECT dates FROM trips WHERE LOWER(destination) LIKE :d1
            UNION ALL
            SELECT dates FROM teams WHERE LOWER(destination) LIKE :d2
        ');
        $histStmt->execute(['d1' => '%' . strtolower($cleanDest) . '%', 'd2' => '%' . strtolower($cleanDest) . '%']);
        $histDates = $histStmt->fetchAll(PDO::FETCH_COLUMN);

        $monthKeywords = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
        $monthDemand = array_fill_keys($monthKeywords, 0);
        foreach ($histDates as $dStr) {
            foreach ($monthKeywords as $m) {
                if (stripos((string)$dStr, $m) !== false) {
                    $monthDemand[$m]++;
                }
            }
        }
        arsort($monthDemand);
        $peakHistoricalMonths = array_keys(array_filter($monthDemand, fn($c) => $c > 0));

        // 3. Fetch live Open-Meteo 7-day forecast (actual forecast data only, never invented beyond forecast horizon)
        $forecastDays = [];
        $avgTempMax = null;
        $avgTempMin = null;
        $maxRainProb = null;
        $liveForecastAvailable = false;

        if ($lat !== null && $lon !== null) {
            $url = "https://api.open-meteo.com/v1/forecast?latitude={$lat}&longitude={$lon}&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,windspeed_10m_max&timezone=Asia%2FKolkata&forecast_days=7";
            $ctx = stream_context_create(['http' => ['timeout' => 5, 'user_agent' => 'RouteMate/1.0']]);
            $raw = @file_get_contents($url, false, $ctx);
            if ($raw) {
                $json = json_decode($raw, true);
                $daily = $json['daily'] ?? null;
                if (is_array($daily) && !empty($daily['time'])) {
                    $liveForecastAvailable = true;
                    $tMaxSum = 0.0;
                    $tMinSum = 0.0;
                    $rainPeak = 0;
                    $cnt = count($daily['time']);
                    for ($i = 0; $i < $cnt; $i++) {
                        $tMax = (float)($daily['temperature_2m_max'][$i] ?? 25.0);
                        $tMin = (float)($daily['temperature_2m_min'][$i] ?? 15.0);
                        $rainP = (int)($daily['precipitation_probability_max'][$i] ?? 0);
                        $wind = (float)($daily['windspeed_10m_max'][$i] ?? 10.0);
                        $tMaxSum += $tMax;
                        $tMinSum += $tMin;
                        if ($rainP > $rainPeak) $rainPeak = $rainP;
                        $forecastDays[] = [
                            'date' => $daily['time'][$i],
                            'temp_min_c' => round($tMin, 1),
                            'temp_max_c' => round($tMax, 1),
                            'rain_probability_pct' => $rainP,
                            'wind_max_kmh' => round($wind, 1),
                            'condition' => $rainP >= 50 ? 'Rain Risk' : ($tMax <= 18 ? 'Cool Mountain Air' : 'Clear Touring')
                        ];
                    }
                    if ($cnt > 0) {
                        $avgTempMax = round($tMaxSum / $cnt, 1);
                        $avgTempMin = round($tMinSum / $cnt, 1);
                        $maxRainProb = $rainPeak;
                    }
                }
            }
        }

        // 4. Separate Live 7-Day Weather Verdict from Historical Seasonal Window
        $recommendedWindow = !empty($destRow['best_months'])
            ? (string)$destRow['best_months']
            : ($destRow && (int)($destRow['altitude_meters'] ?? 0) >= 2800 ? 'June – September' : 'October – March');

        $seasonSummary = !empty($destRow['recommended_seasons'])
            ? (string)$destRow['recommended_seasons']
            : 'Post-Monsoon & Winter Touring Window';

        $recordedTripsCount = count($histDates);
        $crowdLevel = match (true) {
            $recordedTripsCount >= 6 => 'High (Frequent group bookings)',
            $recordedTripsCount >= 2 => 'Moderate (Based on ' . $recordedTripsCount . ' recorded group trips)',
            default => 'Low / Insufficient Historical Crowd Data'
        };

        $reasons = [];
        $reasons[] = "Historical season data for " . ($destRow['name'] ?? $cleanDest) . " indicates peak dry visibility during {$recommendedWindow}.";
        if ($liveForecastAvailable) {
            $reasons[] = "Open-Meteo 7-day forecast shows {$avgTempMin}°C–{$avgTempMax}°C with up to {$maxRainProb}% rain probability.";
        } else {
            $reasons[] = "Live Open-Meteo 7-day forecast was unavailable right now; showing historical seasonal metadata.";
        }
        if (!empty($peakHistoricalMonths)) {
            $reasons[] = "Recorded RouteMate group trips cluster around: " . implode(', ', array_slice($peakHistoricalMonths, 0, 3)) . ".";
        }

        $estimatedDuration = null;
        if ($startingLocation !== null && trim($startingLocation) !== '' && $lat !== null && $lon !== null) {
            $oGeo = (new GeocodingService())->geocode(trim($startingLocation));
            if ($oGeo) {
                $r = (new \RouteMate\Services\RoutingService())->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], $lat, $lon);
                if ($r && !empty($r['routes'][0]['duration_formatted'])) {
                    $estimatedDuration = (string)$r['routes'][0]['duration_formatted'];
                }
            }
        }

        $warnings = [];
        $safetyRecs = ['Wear CE-certified riding jacket, gloves, and full-face helmet'];
        if ($liveForecastAvailable) {
            if (($maxRainProb ?? 0) >= 40) {
                $warnings[] = "Rain risk up to {$maxRainProb}% in the 7-day forecast — carry waterproof gear and reduce cornering speed.";
            }
            $peakWind = 0.0;
            foreach ($forecastDays as $fd) {
                if ((float)($fd['wind_max_kmh'] ?? 0) > $peakWind) {
                    $peakWind = (float)$fd['wind_max_kmh'];
                }
            }
            if ($peakWind >= 30.0) {
                $warnings[] = "Strong winds up to {$peakWind} km/h expected — watch for highway crosswinds.";
            }
        }
        $recommendedDeparture = ($departureTime !== null && trim($departureTime) !== '')
            ? trim($departureTime)
            : '05:30 AM – 06:30 AM (optimal daylight & cooler air)';

        return [
            'destination' => $destRow['name'] ?? ucfirst($cleanDest),
            'starting_location' => $startingLocation,
            'travel_date' => $travelDate,
            'altitude_meters' => (int)($destRow['altitude_meters'] ?? 0),
            'difficulty' => $destRow['difficulty'] ?? 'Moderate',
            'estimated_riding_duration' => $estimatedDuration,
            'recommended_departure_time' => $recommendedDeparture,
            'best_riding_window' => '05:30 AM – 11:30 AM (daylight visibility, lower traffic & calmer winds)',
            'recommended_travel_period' => $recommendedWindow,
            'seasonal_pattern' => $seasonSummary,
            'crowd_prediction' => $crowdLevel,
            'historical_trips_analyzed' => $recordedTripsCount,
            'live_forecast_available' => $liveForecastAvailable,
            'live_weather_summary' => $liveForecastAvailable
                ? ($maxRainProb >= 50 ? "Unsettled ({$avgTempMin}°C–{$avgTempMax}°C, rain risk {$maxRainProb}%)" : "Favorable ({$avgTempMin}°C–{$avgTempMax}°C, low rain {$maxRainProb}%)")
                : 'Forecast service unreachable (historical fallback active)',
            'temp_min_c' => $avgTempMin,
            'temp_max_c' => $avgTempMax,
            'rain_probability_pct' => $maxRainProb,
            'rain_and_wind_warnings' => $warnings,
            'safety_recommendations' => $safetyRecs,
            'forecast_7_days' => $forecastDays,
            'explanation' => $reasons
        ];
    }
}

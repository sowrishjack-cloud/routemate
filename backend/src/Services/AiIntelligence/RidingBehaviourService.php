<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class RidingBehaviourService {
    private const MIN_GPS_SAMPLES = 5;
    private const MIN_ACTIVE_INTERVALS = 3;

    /**
     * Evaluates riding smoothness, speed discipline, acceleration control, and braking behaviour
     * strictly per completed/tracked ride from consecutive GPS telemetry in trip_rider_location_history.
     * Ignores noisy samples (accuracy > 60m, speed > 180km/h, dropout gaps > 120s).
     * Never fabricates 100/100 scores when real movement telemetry is insufficient and never triggers SOS/alerts.
     */
    public function analyzeAndStore(int $userId, ?int $tripId = null): array {
        $db = Database::getConnection();

        // 1. Collect candidate ride IDs recorded in trip_rider_location_history
        $candidateRides = [];
        if ($tripId !== null && $tripId > 0) {
            $candidateRides[] = $tripId;
        } else {
            $ridesStmt = $db->prepare('
                SELECT COALESCE(NULLIF(trip_id, 0), team_id) AS ride_key, MAX(recorded_at) AS last_seen
                FROM trip_rider_location_history
                WHERE user_id = :uid AND COALESCE(NULLIF(trip_id, 0), team_id) > 0
                GROUP BY ride_key
                ORDER BY last_seen DESC
                LIMIT 10
            ');
            $ridesStmt->execute(['uid' => $userId]);
            foreach ($ridesStmt->fetchAll(PDO::FETCH_ASSOC) as $r) {
                $rk = (int)$r['ride_key'];
                if ($rk > 0) {
                    $candidateRides[] = $rk;
                }
            }
        }

        // Load existing valid per-ride history so previous rides can be compared cleanly
        $existingHistory = $this->getUserHistory($db, $userId);
        $latestEvaluated = null;

        foreach (array_reverse($candidateRides) as $rideKey) {
            $eval = $this->evaluateSingleRide($db, $userId, $rideKey, $existingHistory);
            if ($eval !== null) {
                $this->upsertRideScore($db, $userId, $rideKey, $eval);
                $existingHistory = $this->getUserHistory($db, $userId);
                $latestEvaluated = $eval;
            }
        }

        $history = $this->getUserHistory($db, $userId);

        if ($latestEvaluated !== null) {
            $trend = $this->computeTrend($history);
            return [
                'user_id' => $userId,
                'trip_id' => $latestEvaluated['trip_id'],
                'ride_title' => $latestEvaluated['ride_title'],
                'reliable_data' => true,
                'gps_samples_used' => $latestEvaluated['gps_samples_used'],
                'overall_score' => $latestEvaluated['overall_score'],
                'smoothness_score' => $latestEvaluated['smoothness_score'],
                'speed_discipline_score' => $latestEvaluated['speed_discipline_score'],
                'acceleration_score' => $latestEvaluated['acceleration_score'],
                'braking_score' => $latestEvaluated['braking_score'],
                'smoothness_label' => $this->toLabel($latestEvaluated['smoothness_score']),
                'speed_discipline_label' => $this->toLabel($latestEvaluated['speed_discipline_score']),
                'acceleration_control_label' => $this->toLabel($latestEvaluated['acceleration_score']),
                'braking_behaviour_label' => $this->toLabel($latestEvaluated['braking_score']),
                'distance_km' => $latestEvaluated['distance_km'],
                'duration_minutes' => $latestEvaluated['duration_minutes'],
                'avg_speed_kmh' => $latestEvaluated['avg_speed_kmh'],
                'max_speed_kmh' => $latestEvaluated['max_speed_kmh'],
                'harsh_accel_events' => $latestEvaluated['harsh_accel_events'],
                'harsh_brake_events' => $latestEvaluated['harsh_brake_events'],
                'overspeed_events' => $latestEvaluated['overspeed_events'],
                'speed_series' => $latestEvaluated['speed_series'],
                'insights' => $latestEvaluated['insights'],
                'notes' => $latestEvaluated['notes'],
                'history' => $history,
                'trend_delta' => $trend
            ];
        }

        // If no new GPS ride was computed right now, fall back to latest valid stored ride if available
        if (!empty($history)) {
            $top = $history[0];
            $trend = $this->computeTrend($history);
            return [
                'user_id' => $userId,
                'trip_id' => $top['trip_id'],
                'ride_title' => $top['ride_title'],
                'reliable_data' => true,
                'gps_samples_used' => (int)$top['gps_samples_used'],
                'overall_score' => (int)$top['overall_score'],
                'smoothness_score' => (int)$top['smoothness_score'],
                'speed_discipline_score' => (int)$top['speed_discipline_score'],
                'acceleration_score' => (int)$top['acceleration_score'],
                'braking_score' => (int)$top['braking_score'],
                'smoothness_label' => $this->toLabel((int)$top['smoothness_score']),
                'speed_discipline_label' => $this->toLabel((int)$top['speed_discipline_score']),
                'acceleration_control_label' => $this->toLabel((int)$top['acceleration_score']),
                'braking_behaviour_label' => $this->toLabel((int)$top['braking_score']),
                'distance_km' => (float)$top['distance_km'],
                'duration_minutes' => (int)$top['duration_minutes'],
                'avg_speed_kmh' => (float)$top['avg_speed_kmh'],
                'max_speed_kmh' => (float)$top['max_speed_kmh'],
                'harsh_accel_events' => (int)$top['harsh_accel_events'],
                'harsh_brake_events' => (int)$top['harsh_brake_events'],
                'overspeed_events' => (int)$top['overspeed_events'],
                'speed_series' => $top['speed_series'],
                'insights' => $top['insights'],
                'notes' => "Evaluated from your most recent completed GPS ride telemetry ({$top['gps_samples_used']} clean points).",
                'history' => $history,
                'trend_delta' => $trend
            ];
        }

        // Honest insufficient-data state: never fabricate a 100/100 score!
        return [
            'user_id' => $userId,
            'trip_id' => $tripId,
            'ride_title' => null,
            'reliable_data' => false,
            'gps_samples_used' => 0,
            'overall_score' => null,
            'smoothness_score' => null,
            'speed_discipline_score' => null,
            'acceleration_score' => null,
            'braking_score' => null,
            'smoothness_label' => 'Insufficient Data',
            'speed_discipline_label' => 'Insufficient Data',
            'acceleration_control_label' => 'Insufficient Data',
            'braking_behaviour_label' => 'Insufficient Data',
            'distance_km' => 0.0,
            'duration_minutes' => 0,
            'avg_speed_kmh' => 0.0,
            'max_speed_kmh' => 0.0,
            'harsh_accel_events' => 0,
            'harsh_brake_events' => 0,
            'overspeed_events' => 0,
            'speed_series' => [],
            'insights' => [
                'Not enough moving GPS telemetry has been recorded for a ride yet.',
                'Start live ride navigation so RouteMate can analyze real smoothness, speed discipline, acceleration, and braking.'
            ],
            'notes' => 'Not enough riding data to calculate your score.',
            'history' => [],
            'trend_delta' => 0
        ];
    }

    private function evaluateSingleRide(PDO $db, int $userId, int $rideId, array $priorHistory): ?array {
        $stmt = $db->prepare('
            SELECT latitude, longitude, speed, bearing, accuracy, recorded_at
            FROM trip_rider_location_history
            WHERE user_id = :uid AND (trip_id = :rid1 OR team_id = :rid2)
            ORDER BY recorded_at ASC, id ASC
            LIMIT 400
        ');
        $stmt->execute(['uid' => $userId, 'rid1' => $rideId, 'rid2' => $rideId]);
        $raw = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $clean = [];
        foreach ($raw as $row) {
            $acc = (float)($row['accuracy'] ?? 0.0);
            $spd = (float)($row['speed'] ?? 0.0);
            $lat = (float)($row['latitude'] ?? 0.0);
            $lng = (float)($row['longitude'] ?? 0.0);
            if ($acc <= 60.0 && $spd >= 0.0 && $spd <= 180.0 && ($lat != 0.0 || $lng != 0.0)) {
                $clean[] = [
                    'lat' => $lat,
                    'lng' => $lng,
                    'speed_kmh' => $spd,
                    'ts' => strtotime((string)$row['recorded_at']) ?: 0,
                    'time_label' => date('H:i', strtotime((string)$row['recorded_at']) ?: time())
                ];
            }
        }

        if (count($clean) < self::MIN_GPS_SAMPLES) {
            return null;
        }

        $harshAccel = 0;
        $harshBrake = 0;
        $overspeed = 0;
        $excessSpeedSum = 0.0;
        $speedDeltas = [];
        $activeIntervals = 0;
        $distanceKm = 0.0;
        $movingIntervals = 0;

        $speeds = [];
        foreach ($clean as $pt) {
            $speeds[] = $pt['speed_kmh'];
        }

        for ($i = 1; $i < count($clean); $i++) {
            $dt = $clean[$i]['ts'] - $clean[$i - 1]['ts'];
            if ($dt <= 0 || $dt > 120) {
                continue; // Skip dropouts without penalizing rider
            }

            $segKm = $this->haversineKm($clean[$i - 1]['lat'], $clean[$i - 1]['lng'], $clean[$i]['lat'], $clean[$i]['lng']);
            // Discard unrealistic GPS jump (> 5km in <= 30s)
            if ($dt <= 30 && $segKm > 5.0) {
                continue;
            }
            $distanceKm += $segKm;

            $v1Kmh = $clean[$i - 1]['speed_kmh'];
            $v2Kmh = $clean[$i]['speed_kmh'];
            $v1Ms = $v1Kmh / 3.6;
            $v2Ms = $v2Kmh / 3.6;
            $accelMs2 = ($v2Ms - $v1Ms) / $dt;

            if ($v1Kmh >= 3.0 || $v2Kmh >= 3.0 || $segKm >= 0.015) {
                $movingIntervals++;
            }

            $speedDeltas[] = abs($v2Kmh - $v1Kmh);
            if ($accelMs2 > 2.6) {
                $harshAccel++;
            }
            if ($accelMs2 < -3.0) {
                $harshBrake++;
            }
            if ($v2Kmh > 95.0) {
                $overspeed++;
                $excessSpeedSum += ($v2Kmh - 95.0);
            }
            $activeIntervals++;
        }

        // Require actual consecutive intervals with movement (never score a stationary 0 km/h stub as 100/100)
        if ($activeIntervals < self::MIN_ACTIVE_INTERVALS || $movingIntervals < 2) {
            return null;
        }

        $evalSteps = max(1, $activeIntervals);
        $avgSpeed = array_sum($speeds) / count($speeds);
        $maxSpeed = max($speeds);
        $avgDelta = !empty($speedDeltas) ? array_sum($speedDeltas) / count($speedDeltas) : 0.0;

        // Speed standard deviation among moving points
        $variance = 0.0;
        foreach ($speeds as $sp) {
            $variance += ($sp - $avgSpeed) ** 2;
        }
        $stdDev = sqrt($variance / count($speeds));

        // Scoring breakdown (35..100 scale avoiding blanket 100 defaults)
        $smoothnessScore = (int)round(max(35, min(100, 99 - ($avgDelta * 2.3) - ($stdDev * 0.40))));
        $avgExcess = $overspeed > 0 ? ($excessSpeedSum / $overspeed) : 0.0;
        $disciplineScore = (int)round(max(35, min(100, 99 - (($overspeed / $evalSteps) * 145) - ($avgExcess * 0.45))));
        $accelScore = (int)round(max(35, min(100, 99 - (($harshAccel / $evalSteps) * 185))));
        $brakeScore = (int)round(max(35, min(100, 99 - (($harshBrake / $evalSteps) * 200))));
        $overall = (int)round(($smoothnessScore * 0.30) + ($disciplineScore * 0.30) + ($accelScore * 0.20) + ($brakeScore * 0.20));

        $durationMins = max(1, (int)round(($clean[count($clean) - 1]['ts'] - $clean[0]['ts']) / 60));

        // Sample up to 24 speed points for clean charting
        $series = [];
        $step = max(1, (int)floor(count($clean) / 24));
        for ($i = 0; $i < count($clean); $i += $step) {
            $series[] = [
                't' => $clean[$i]['time_label'],
                'speed' => round($clean[$i]['speed_kmh'], 1)
            ];
        }

        // Resolve human-readable ride title
        $rideTitle = $this->resolveRideTitle($db, $rideId);

        // Deterministic comparison & event insights
        $insights = [];
        $prevOther = null;
        foreach ($priorHistory as $ph) {
            if ((int)$ph['trip_id'] !== $rideId) {
                $prevOther = $ph;
                break;
            }
        }
        if ($prevOther !== null) {
            $smoothDiff = $smoothnessScore - (int)$prevOther['smoothness_score'];
            if ($smoothDiff >= 3) {
                $insights[] = "Your speed consistency improved by +{$smoothDiff} pts compared with your previous ride.";
            } elseif ($smoothDiff <= -3) {
                $insights[] = "Speed consistency dropped by " . abs($smoothDiff) . " pts compared with your previous ride.";
            }
            $accelDiff = $accelScore - (int)$prevOther['acceleration_score'];
            if ($accelDiff >= 4) {
                $insights[] = "Your acceleration control was smoother during this trip (+{$accelDiff} pts).";
            }
        }
        if ($harshAccel > 0 || $harshBrake > 0) {
            $insights[] = "Detected {$harshAccel} sharp acceleration(s) and {$harshBrake} hard braking event(s) over {$evalSteps} GPS intervals.";
        } else {
            $insights[] = "Zero harsh braking or sudden acceleration spikes across {$evalSteps} reliable GPS intervals.";
        }
        if ($avgDelta > 8.5) {
            $insights[] = "Frequent sudden speed changes detected (avg step delta " . round($avgDelta, 1) . " km/h).";
        } else {
            $insights[] = "Steady cruising rhythm maintained (avg " . round($avgSpeed, 1) . " km/h, max " . round($maxSpeed, 1) . " km/h).";
        }
        if ($overspeed > 0) {
            $insights[] = "Speed exceeded 95 km/h on {$overspeed} interval(s); steadier pacing boosts Speed Discipline.";
        }

        return [
            'trip_id' => $rideId,
            'ride_title' => $rideTitle,
            'gps_samples_used' => count($clean),
            'overall_score' => $overall,
            'smoothness_score' => $smoothnessScore,
            'speed_discipline_score' => $disciplineScore,
            'acceleration_score' => $accelScore,
            'braking_score' => $brakeScore,
            'distance_km' => round($distanceKm, 2),
            'duration_minutes' => $durationMins,
            'avg_speed_kmh' => round($avgSpeed, 1),
            'max_speed_kmh' => round($maxSpeed, 1),
            'harsh_accel_events' => $harshAccel,
            'harsh_brake_events' => $harshBrake,
            'overspeed_events' => $overspeed,
            'speed_series' => $series,
            'insights' => $insights,
            'notes' => "Computed from " . count($clean) . " clean GPS samples over " . round($distanceKm, 1) . " km ({$durationMins} min)."
        ];
    }

    private function upsertRideScore(PDO $db, int $userId, int $rideId, array $eval): void {
        try {
            $chk = $db->prepare('SELECT id FROM rider_behaviour_scores WHERE user_id = :uid AND trip_id = :tid LIMIT 1');
            $chk->execute(['uid' => $userId, 'tid' => $rideId]);
            $existingId = $chk->fetchColumn();

            $seriesJson = json_encode($eval['speed_series']);
            $insightsJson = json_encode($eval['insights']);

            if ($existingId) {
                $upd = $db->prepare('
                    UPDATE rider_behaviour_scores
                    SET ride_title = :rtitle, overall_score = :ov, smoothness_score = :sm,
                        speed_discipline_score = :sd, acceleration_score = :ac, braking_score = :br,
                        gps_samples_used = :cnt, distance_km = :dist, duration_minutes = :dur,
                        avg_speed_kmh = :avg_spd, max_speed_kmh = :max_spd,
                        harsh_accel_events = :ha, harsh_brake_events = :hb, overspeed_events = :os,
                        speed_series_json = :ser, insights_json = :ins, reliable_data = 1, notes = :notes,
                        computed_at = NOW()
                    WHERE id = :id
                ');
                $upd->execute([
                    'rtitle' => $eval['ride_title'],
                    'ov' => $eval['overall_score'],
                    'sm' => $eval['smoothness_score'],
                    'sd' => $eval['speed_discipline_score'],
                    'ac' => $eval['acceleration_score'],
                    'br' => $eval['braking_score'],
                    'cnt' => $eval['gps_samples_used'],
                    'dist' => $eval['distance_km'],
                    'dur' => $eval['duration_minutes'],
                    'avg_spd' => $eval['avg_speed_kmh'],
                    'max_spd' => $eval['max_speed_kmh'],
                    'ha' => $eval['harsh_accel_events'],
                    'hb' => $eval['harsh_brake_events'],
                    'os' => $eval['overspeed_events'],
                    'ser' => $seriesJson,
                    'ins' => $insightsJson,
                    'notes' => $eval['notes'],
                    'id' => (int)$existingId
                ]);
            } else {
                $ins = $db->prepare('
                    INSERT INTO rider_behaviour_scores
                        (user_id, trip_id, ride_title, overall_score, smoothness_score, speed_discipline_score,
                         acceleration_score, braking_score, gps_samples_used, distance_km, duration_minutes,
                         avg_speed_kmh, max_speed_kmh, harsh_accel_events, harsh_brake_events, overspeed_events,
                         speed_series_json, insights_json, reliable_data, notes)
                    VALUES
                        (:uid, :tid, :rtitle, :ov, :sm, :sd, :ac, :br, :cnt, :dist, :dur,
                         :avg_spd, :max_spd, :ha, :hb, :os, :ser, :ins, 1, :notes)
                ');
                $ins->execute([
                    'uid' => $userId,
                    'tid' => $rideId,
                    'rtitle' => $eval['ride_title'],
                    'ov' => $eval['overall_score'],
                    'sm' => $eval['smoothness_score'],
                    'sd' => $eval['speed_discipline_score'],
                    'ac' => $eval['acceleration_score'],
                    'br' => $eval['braking_score'],
                    'cnt' => $eval['gps_samples_used'],
                    'dist' => $eval['distance_km'],
                    'dur' => $eval['duration_minutes'],
                    'avg_spd' => $eval['avg_speed_kmh'],
                    'max_spd' => $eval['max_speed_kmh'],
                    'ha' => $eval['harsh_accel_events'],
                    'hb' => $eval['harsh_brake_events'],
                    'os' => $eval['overspeed_events'],
                    'ser' => $seriesJson,
                    'ins' => $insightsJson,
                    'notes' => $eval['notes']
                ]);
            }
        } catch (\Throwable $e) {
            // Non-blocking
        }
    }

    public function getUserHistory(PDO $db, int $userId): array {
        // Filter strictly to valid per-ride scores (trip_id IS NOT NULL) so legacy unkeyed placeholder rows never duplicate
        $stmt = $db->prepare('
            SELECT id, trip_id, ride_title, overall_score, smoothness_score, speed_discipline_score,
                   acceleration_score, braking_score, gps_samples_used, distance_km, duration_minutes,
                   avg_speed_kmh, max_speed_kmh, harsh_accel_events, harsh_brake_events, overspeed_events,
                   speed_series_json, insights_json, notes, computed_at
            FROM rider_behaviour_scores
            WHERE user_id = :uid AND trip_id IS NOT NULL AND trip_id > 0 AND reliable_data = 1 AND gps_samples_used >= 5
            ORDER BY computed_at DESC, id DESC
            LIMIT 15
        ');
        $stmt->execute(['uid' => $userId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        foreach ($rows as &$row) {
            $row['trip_id'] = (int)$row['trip_id'];
            $row['overall_score'] = (int)$row['overall_score'];
            $row['smoothness_score'] = (int)$row['smoothness_score'];
            $row['speed_discipline_score'] = (int)$row['speed_discipline_score'];
            $row['acceleration_score'] = (int)$row['acceleration_score'];
            $row['braking_score'] = (int)$row['braking_score'];
            $row['gps_samples_used'] = (int)$row['gps_samples_used'];
            $row['distance_km'] = round((float)$row['distance_km'], 2);
            $row['duration_minutes'] = (int)$row['duration_minutes'];
            $row['avg_speed_kmh'] = round((float)$row['avg_speed_kmh'], 1);
            $row['max_speed_kmh'] = round((float)$row['max_speed_kmh'], 1);
            $row['harsh_accel_events'] = (int)$row['harsh_accel_events'];
            $row['harsh_brake_events'] = (int)$row['harsh_brake_events'];
            $row['overspeed_events'] = (int)$row['overspeed_events'];
            $row['ride_title'] = !empty($row['ride_title']) ? (string)$row['ride_title'] : $this->resolveRideTitle($db, (int)$row['trip_id']);
            $series = json_decode((string)($row['speed_series_json'] ?? '[]'), true);
            $insights = json_decode((string)($row['insights_json'] ?? '[]'), true);
            $row['speed_series'] = is_array($series) ? $series : [];
            $row['insights'] = is_array($insights) ? $insights : [];
            unset($row['speed_series_json'], $row['insights_json']);
        }
        unset($row);

        return $rows;
    }

    private function resolveRideTitle(PDO $db, int $rideId): string {
        try {
            $tStmt = $db->prepare('SELECT title, destination FROM trips WHERE id = :id LIMIT 1');
            $tStmt->execute(['id' => $rideId]);
            $tr = $tStmt->fetch(PDO::FETCH_ASSOC);
            if ($tr) {
                return !empty($tr['title']) ? (string)$tr['title'] : ((string)$tr['destination'] ?: "Trip #{$rideId}");
            }
            $tmStmt = $db->prepare('SELECT name, destination FROM teams WHERE id = :id LIMIT 1');
            $tmStmt->execute(['id' => $rideId]);
            $tm = $tmStmt->fetch(PDO::FETCH_ASSOC);
            if ($tm) {
                return !empty($tm['name']) ? (string)$tm['name'] : ((string)$tm['destination'] ?: "Ride #{$rideId}");
            }
        } catch (\Throwable $ignored) {}
        return "Ride #{$rideId}";
    }

    private function computeTrend(array $history): int {
        if (count($history) < 2) {
            return 0;
        }
        return (int)$history[0]['overall_score'] - (int)$history[1]['overall_score'];
    }

    private function toLabel(int $score): string {
        return match (true) {
            $score >= 88 => 'Very Good',
            $score >= 75 => 'Good',
            $score >= 60 => 'Moderate',
            default => 'Needs Focus'
        };
    }

    private function haversineKm(float $lat1, float $lon1, float $lat2, float $lon2): float {
        $r = 6371.0;
        $dLat = deg2rad($lat2 - $lat1);
        $dLon = deg2rad($lon2 - $lon1);
        $a = sin($dLat / 2) ** 2 + cos(deg2rad($lat1)) * cos(deg2rad($lat2)) * (sin($dLon / 2) ** 2);
        return $r * (2 * atan2(sqrt($a), sqrt(max(0.0, 1 - $a))));
    }
}

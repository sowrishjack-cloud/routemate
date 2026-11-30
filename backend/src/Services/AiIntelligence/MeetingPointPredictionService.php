<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class MeetingPointPredictionService {
    public function predictForTrip(int $tripOrTeamId, int $callerId): array {
        $db = Database::getConnection();

        // Gather authorized accepted members of this trip/team
        $memberIds = [];
        $q1 = $db->prepare('SELECT DISTINCT user_id FROM team_members WHERE team_id = :tid AND status = "approved"');
        $q1->execute(['tid' => $tripOrTeamId]);
        foreach ($q1->fetchAll(PDO::FETCH_COLUMN) as $u) $memberIds[] = (int)$u;

        $q2 = $db->prepare('SELECT sender_id, receiver_id FROM rider_connection_requests WHERE (team_id = :tid OR trip_id = :tid2) AND status = "accepted"');
        $q2->execute(['tid' => $tripOrTeamId, 'tid2' => $tripOrTeamId]);
        foreach ($q2->fetchAll(PDO::FETCH_ASSOC) as $row) {
            $memberIds[] = (int)$row['sender_id'];
            $memberIds[] = (int)$row['receiver_id'];
        }

        $teamStmt = $db->prepare('SELECT id, leader_id, name, destination FROM teams WHERE id = :id LIMIT 1');
        $teamStmt->execute(['id' => $tripOrTeamId]);
        $team = $teamStmt->fetch(PDO::FETCH_ASSOC);
        if ($team && !empty($team['leader_id'])) {
            $memberIds[] = (int)$team['leader_id'];
        }

        $memberIds = array_values(array_unique(array_filter($memberIds, fn($v) => $v > 0)));
        if (!empty($memberIds) && !in_array($callerId, $memberIds, true)) {
            return ['unauthorized' => true];
        }

        $mpStmt = $db->prepare('SELECT id, lat, lng, label, status, updated_at FROM trip_meeting_points WHERE trip_id = :tid LIMIT 1');
        $mpStmt->execute(['tid' => $tripOrTeamId]);
        $mp = $mpStmt->fetch(PDO::FETCH_ASSOC);

        if (!$mp) {
            return [
                'unauthorized' => false,
                'trip_id' => $tripOrTeamId,
                'has_meeting_point' => false,
                'meeting_point' => null,
                'predictions' => [],
                'group_split_warning' => false,
                'message' => 'No meeting point set for this trip yet.'
            ];
        }

        $mpLat = (float)$mp['lat'];
        $mpLng = (float)$mp['lng'];

        $preds = [];
        $etaValues = [];

        foreach ($memberIds as $uid) {
            $uStmt = $db->prepare('SELECT id, full_name FROM users WHERE id = :id LIMIT 1');
            $uStmt->execute(['id' => $uid]);
            $uRow = $uStmt->fetch(PDO::FETCH_ASSOC);
            if (!$uRow) continue;

            // Fetch recent GPS speed history for this rider from trip_rider_locations
            $locStmt = $db->prepare('
                SELECT latitude, longitude, speed, bearing, accuracy, updated_at,
                       TIMESTAMPDIFF(SECOND, updated_at, NOW()) AS secs_ago
                FROM trip_rider_locations
                WHERE user_id = :uid AND (trip_id = :tid OR is_sharing = 1)
                ORDER BY updated_at DESC
                LIMIT 15
            ');
            $locStmt->execute(['uid' => $uid, 'tid' => $tripOrTeamId]);
            $locRows = $locStmt->fetchAll(PDO::FETCH_ASSOC);

            if (empty($locRows)) {
                $preds[] = [
                    'rider_id' => $uid,
                    'rider_name' => $uRow['full_name'],
                    'has_gps' => false,
                    'distance_remaining_km' => null,
                    'predicted_speed_kmh' => null,
                    'eta_minutes' => null,
                    'expected_arrival_time' => 'No GPS fix',
                    'delay_minutes' => 0,
                    'is_likely_late' => false,
                    'off_route_warning' => false,
                    'status' => 'No GPS data yet'
                ];
                continue;
            }

            $latest = $locRows[0];
            $distKm = $this->haversineKm((float)$latest['latitude'], (float)$latest['longitude'], $mpLat, $mpLng);

            // Compute reliable historical moving average speed
            $validSpeeds = [];
            foreach ($locRows as $lr) {
                if ((float)$lr['accuracy'] <= 60.0 && (float)$lr['speed'] >= 2.0 && (float)$lr['speed'] <= 150.0) {
                    $validSpeeds[] = (float)$lr['speed'];
                }
            }
            $histAvgSpeed = !empty($validSpeeds) ? (array_sum($validSpeeds) / count($validSpeeds)) : 35.0;
            $curSpeed = (float)$latest['speed'] > 2.0 ? (float)$latest['speed'] : $histAvgSpeed;
            $blendedSpeed = max(15.0, ($curSpeed * 0.45) + ($histAvgSpeed * 0.55));

            $etaMins = $distKm <= 0.10 ? 0 : (int)round(($distKm / $blendedSpeed) * 60.0);
            $expectedTime = date('h:i A', time() + ($etaMins * 60));

            // Off-route check: if oldest vs latest GPS moved further away from MP when accuracy is reliable
            $offRoute = false;
            if (count($locRows) >= 3 && (float)$latest['accuracy'] <= 45.0) {
                $older = $locRows[min(4, count($locRows) - 1)];
                $oldDistKm = $this->haversineKm((float)$older['latitude'], (float)$older['longitude'], $mpLat, $mpLng);
                if ($distKm > ($oldDistKm + 0.4) && $distKm > 0.5) {
                    $offRoute = true;
                }
            }

            $etaValues[] = $etaMins;
            $preds[] = [
                'rider_id' => $uid,
                'rider_name' => $uRow['full_name'],
                'has_gps' => true,
                'distance_remaining_km' => round($distKm, 2),
                'predicted_speed_kmh' => round($blendedSpeed, 1),
                'eta_minutes' => $etaMins,
                'expected_arrival_time' => $distKm <= 0.10 ? 'Arrived' : $expectedTime,
                'delay_minutes' => 0,
                'is_likely_late' => false,
                'off_route_warning' => $offRoute,
                'last_seen_seconds' => max(0, (int)$latest['secs_ago']),
                'status' => $distKm <= 0.10 ? 'Arrived' : ((int)$latest['secs_ago'] > 45 ? 'Stale GPS' : ($offRoute ? 'Possible Off-Route' : 'On Route'))
            ];
        }

        // Compute relative lateness vs earliest/median arriving rider
        $groupSplit = false;
        if (count($etaValues) >= 2) {
            sort($etaValues);
            $medianEta = $etaValues[(int)floor(count($etaValues) / 2)];
            foreach ($preds as &$p) {
                if ($p['eta_minutes'] !== null) {
                    $delay = max(0, (int)$p['eta_minutes'] - $medianEta);
                    $p['delay_minutes'] = $delay;
                    $p['is_likely_late'] = $delay >= 10;
                    if ($delay >= 15) $groupSplit = true;
                }
            }
            unset($p);
        }

        return [
            'unauthorized' => false,
            'trip_id' => $tripOrTeamId,
            'team_name' => $team['name'] ?? "Trip #{$tripOrTeamId}",
            'has_meeting_point' => true,
            'meeting_point' => [
                'label' => $mp['label'],
                'lat' => $mpLat,
                'lng' => $mpLng,
                'status' => $mp['status']
            ],
            'group_split_warning' => $groupSplit,
            'predictions' => $preds
        ];
    }

    private function haversineKm(float $lat1, float $lon1, float $lat2, float $lon2): float {
        $r = 6371.0;
        $dLat = deg2rad($lat2 - $lat1);
        $dLon = deg2rad($lon2 - $lon1);
        $a = sin($dLat / 2) ** 2 + cos(deg2rad($lat1)) * cos(deg2rad($lat2)) * (sin($dLon / 2) ** 2);
        return $r * 2 * atan2(sqrt($a), sqrt(1 - $a));
    }
}

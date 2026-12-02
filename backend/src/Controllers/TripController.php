<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class TripController {
    public function index(): void {
        $db = Database::getConnection();

        $stmt = $db->query('
            SELECT t.*, u.full_name AS creator_name, u.avatar_url AS creator_avatar
            FROM trips t
            JOIN users u ON t.creator_id = u.id
            ORDER BY t.id DESC
        ');
        $trips = $stmt->fetchAll(PDO::FETCH_ASSOC);

        Response::success($trips, 'Trips retrieved successfully');
    }

    public function show(int $id): void {
        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT t.*, u.full_name AS creator_name, u.avatar_url AS creator_avatar
            FROM trips t
            JOIN users u ON t.creator_id = u.id
            WHERE t.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $id]);
        $trip = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$trip) {
            Response::error('Trip not found', 404);
        }

        Response::success($trip, 'Trip details');
    }

    public function create(): void {
        $user = AuthMiddleware::authenticate(true);
        if (!$user) {
            $db = Database::getConnection();
            $stmt = $db->query('SELECT id, email, full_name, avatar_url FROM users WHERE id = 1 LIMIT 1');
            $user = $stmt->fetch(PDO::FETCH_ASSOC);
        }
        $userId = (int)($user['id'] ?? 1);

        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        $title = trim((string)($input['title'] ?? ''));
        $destination = trim((string)($input['destination'] ?? ''));
        $startingPoint = trim((string)($input['starting_point'] ?? $input['start_location'] ?? ''));
        $dates = trim((string)($input['dates'] ?? ''));
        if (empty($dates) && !empty($input['start_date'])) {
            $dates = $input['start_date'] . (!empty($input['end_date']) ? ' to ' . $input['end_date'] : '');
        }

        if (empty($title) || empty($destination) || empty($startingPoint)) {
            Response::error('Title, destination, and starting point are required fields', 422);
        }

        $budget = isset($input['budget']) ? (int)$input['budget'] : 3000;
        $distance = trim((string)($input['distance'] ?? $input['distance_km'] ?? ''));
        $duration = trim((string)($input['duration'] ?? ''));

        // If distance/duration not provided, calculate using real OSRM road routing
        if (empty($distance) || $distance === '150 km' || $distance === '160 km' || $distance === 'Not calculated yet') {
            $routing = new \RouteMate\Services\RoutingService();
            $geocoding = new \RouteMate\Services\GeocodingService();
            $oGeo = $geocoding->geocode($startingPoint);
            $dGeo = $geocoding->geocode($destination);
            if ($oGeo && $dGeo) {
                $r = $routing->calculateRoute((float)$oGeo['lat'], (float)$oGeo['lon'], (float)$dGeo['lat'], (float)$dGeo['lon']);
                if (!empty($r['routes'][0]['distance_km'])) {
                    $distance = round((float)$r['routes'][0]['distance_km']) . ' km';
                    $duration = $r['routes'][0]['duration_formatted'] ?? '1 day';
                }
            }
            if (empty($distance) || $distance === '150 km' || $distance === '160 km') {
                $distance = 'Not calculated yet';
                $duration = 'Not calculated yet';
            }
        }

        $meetingPoint = trim((string)($input['meeting_point'] ?? $startingPoint));
        $levelRequired = $input['level_required'] ?? $input['experience_required'] ?? 'Any';
        $validLevels = ['Any', 'Beginner', 'Intermediate', 'Experienced'];
        if (!in_array($levelRequired, $validLevels, true)) {
            $levelRequired = 'Any';
        }

        $description = trim((string)($input['description'] ?? ''));
        $maxCapacity = isset($input['max_capacity']) ? (int)$input['max_capacity'] : (isset($input['max_members']) ? (int)$input['max_members'] : 6);

        $db = Database::getConnection();

        try {
            $stmt = $db->prepare('
                INSERT INTO trips (
                    creator_id, title, destination, starting_point, dates, distance, duration,
                    budget, meeting_point, level_required, description, rider_count_display,
                    max_capacity, current_joined, status
                ) VALUES (
                    :creator_id, :title, :destination, :starting_point, :dates, :distance, :duration,
                    :budget, :meeting_point, :level_required, :description, "1 rider",
                    :max_capacity, 1, "open"
                )
            ');

            $stmt->execute([
                'creator_id' => $userId,
                'title' => $title,
                'destination' => $destination,
                'starting_point' => $startingPoint,
                'dates' => $dates,
                'distance' => $distance,
                'duration' => $duration,
                'budget' => $budget,
                'meeting_point' => $meetingPoint,
                'level_required' => $levelRequired,
                'description' => $description,
                'max_capacity' => $maxCapacity
            ]);

            $tripId = (int)$db->lastInsertId();

            Response::success([
                'id' => $tripId,
                'title' => $title,
                'destination' => $destination,
                'starting_point' => $startingPoint,
                'dates' => $dates,
                'distance' => $distance,
                'duration' => $duration,
                'budget' => $budget,
                'meeting_point' => $meetingPoint,
                'status' => 'open'
            ], 'Trip created successfully', 201);

        } catch (\Exception $e) {
            Response::error('Failed to create trip: ' . $e->getMessage(), 500);
        }
    }

    public function requestJoin(int $tripId): void {
        $user = AuthMiddleware::authenticate(true);
        if (!$user) {
            $db = Database::getConnection();
            $stmt = $db->query('SELECT id, email, full_name, avatar_url FROM users WHERE id = 1 LIMIT 1');
            $user = $stmt->fetch(PDO::FETCH_ASSOC);
        }
        $userId = (int)($user['id'] ?? 1);

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT * FROM trips WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $tripId]);
        $trip = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$trip) {
            Response::error('Trip not found', 404);
        }

        if ((int)$trip['creator_id'] === $userId) {
            Response::error('You are the host of this trip', 400);
        }

        if ($trip['status'] === 'full') {
            Response::error('This trip has reached its maximum capacity of riders', 400);
        }

        try {
            $db->beginTransaction();

            $checkStmt = $db->prepare('SELECT id, status FROM trip_requests WHERE trip_id = :trip_id AND user_id = :user_id LIMIT 1');
            $checkStmt->execute(['trip_id' => $tripId, 'user_id' => $userId]);
            $existing = $checkStmt->fetch(PDO::FETCH_ASSOC);

            if ($existing) {
                if ($existing['status'] === 'accepted') {
                    $db->rollBack();
                    Response::error('You are already an accepted member of this trip!', 400);
                }
                if ($existing['status'] === 'pending') {
                    $db->rollBack();
                    Response::error('You already have a pending join request for this trip.', 400);
                }
            }

            $reqStmt = $db->prepare('
                INSERT INTO trip_requests (trip_id, user_id, status, created_at)
                VALUES (:trip_id, :user_id, "pending", NOW())
                ON DUPLICATE KEY UPDATE status = "pending", updated_at = NOW()
            ');
            $reqStmt->execute(['trip_id' => $tripId, 'user_id' => $userId]);

            // Also mirror as rider_connection_request so host gets an incoming request
            $rcrStmt = $db->prepare('
                INSERT INTO rider_connection_requests (sender_id, receiver_id, trip_id, start_location, destination, travel_date, proposed_budget, message, status, created_at)
                VALUES (:sender_id, :receiver_id, :trip_id, :start, :dest, :dates, :budget, "Requested to join your trip", "pending", NOW())
                ON DUPLICATE KEY UPDATE status = "pending"
            ');
            $rcrStmt->execute([
                'sender_id' => $userId,
                'receiver_id' => (int)$trip['creator_id'],
                'trip_id' => $tripId,
                'start' => $trip['starting_point'],
                'dest' => $trip['destination'],
                'dates' => $trip['dates'],
                'budget' => (int)$trip['budget']
            ]);

            $notifMsg = "{$user['full_name']} requested to join your trip to {$trip['destination']}.";
            $notifStmt = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:user_id, "New Trip Join Request!", :msg, "trip_invite")
            ');
            $notifStmt->execute([
                'user_id' => (int)$trip['creator_id'],
                'msg' => $notifMsg
            ]);

            $db->commit();

            Response::success([
                'trip_id' => $tripId,
                'status' => 'pending'
            ], 'Join request submitted to trip host!');

        } catch (\Exception $e) {
            $db->rollBack();
            Response::error('Failed to submit join request: ' . $e->getMessage(), 500);
        }
    }

    public function getTripStatus(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)($user['id'] ?? 0);

        if ($userId <= 0) {
            Response::success(['is_requested' => false, 'status' => null]);
        }

        $db = Database::getConnection();
        $stmt = $db->prepare('SELECT status FROM trip_requests WHERE trip_id = :trip_id AND user_id = :user_id LIMIT 1');
        $stmt->execute(['trip_id' => $tripId, 'user_id' => $userId]);
        $req = $stmt->fetch(PDO::FETCH_ASSOC);

        Response::success([
            'is_requested' => !empty($req),
            'status' => $req ? $req['status'] : null
        ]);
    }

    private function resolveTripOrTeam(PDO $db, int $id, int $callerId = 0): ?array {
        if ($callerId > 0) {
            $teamAuth = $db->prepare('
                SELECT t.id, t.leader_id AS creator_id, t.name AS title, t.destination, t.starting_point,
                       t.meeting_point, t.meeting_point_lat, t.meeting_point_lng, t.trip_phase, "teams" AS source_table
                FROM teams t
                WHERE t.id = :id
                  AND (
                      t.leader_id = :c1
                      OR EXISTS (SELECT 1 FROM team_members tm WHERE tm.team_id = t.id AND tm.user_id = :c2 AND tm.status = "approved")
                      OR EXISTS (SELECT 1 FROM rider_connection_requests rcr WHERE rcr.team_id = t.id AND (rcr.sender_id = :c3 OR rcr.receiver_id = :c4) AND rcr.status = "accepted")
                  )
                LIMIT 1
            ');
            $teamAuth->execute(['id' => $id, 'c1' => $callerId, 'c2' => $callerId, 'c3' => $callerId, 'c4' => $callerId]);
            $authTeam = $teamAuth->fetch(PDO::FETCH_ASSOC);
            if ($authTeam) return $authTeam;

            $tripAuth = $db->prepare('
                SELECT tr.id, tr.creator_id, tr.title, tr.destination, tr.starting_point,
                       tr.meeting_point, tr.meeting_point_lat, tr.meeting_point_lng, tr.trip_phase, "trips" AS source_table
                FROM trips tr
                WHERE tr.id = :id
                  AND (
                      tr.creator_id = :c1
                      OR EXISTS (SELECT 1 FROM trip_requests req WHERE req.trip_id = tr.id AND req.user_id = :c2 AND req.status = "accepted")
                      OR EXISTS (SELECT 1 FROM rider_connection_requests rcr WHERE rcr.trip_id = tr.id AND (rcr.sender_id = :c3 OR rcr.receiver_id = :c4) AND rcr.status = "accepted")
                  )
                LIMIT 1
            ');
            $tripAuth->execute(['id' => $id, 'c1' => $callerId, 'c2' => $callerId, 'c3' => $callerId, 'c4' => $callerId]);
            $authTrip = $tripAuth->fetch(PDO::FETCH_ASSOC);
            if ($authTrip) return $authTrip;
        }

        $tripStmt = $db->prepare('SELECT id, creator_id, title, destination, starting_point, meeting_point, meeting_point_lat, meeting_point_lng, trip_phase, "trips" AS source_table FROM trips WHERE id = :id LIMIT 1');
        $tripStmt->execute(['id' => $id]);
        $trip = $tripStmt->fetch(PDO::FETCH_ASSOC);
        if ($trip) return $trip;

        $teamStmt = $db->prepare('SELECT id, leader_id AS creator_id, name AS title, destination, starting_point, meeting_point, meeting_point_lat, meeting_point_lng, trip_phase, "teams" AS source_table FROM teams WHERE id = :id LIMIT 1');
        $teamStmt->execute(['id' => $id]);
        $team = $teamStmt->fetch(PDO::FETCH_ASSOC);
        return $team ?: null;
    }

    private function getConnectedUserIds(PDO $db, int $tripOrTeamId, int $callerId, bool $includeCaller = true): array {
        $ids = $includeCaller ? [$callerId] : [];

        // 1. Approved team members
        try {
            $qTeam = $db->prepare('SELECT DISTINCT user_id FROM team_members WHERE team_id = :id AND status = "approved"');
            $qTeam->execute(['id' => $tripOrTeamId]);
            foreach ($qTeam->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;
        } catch (\Throwable $e) {}

        // 2. Accepted trip_requests
        try {
            $qTrip = $db->prepare('SELECT DISTINCT user_id FROM trip_requests WHERE trip_id = :id AND status = "accepted"');
            $qTrip->execute(['id' => $tripOrTeamId]);
            foreach ($qTrip->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;
        } catch (\Throwable $e) {}

        // 3. Accepted connection requests for this trip_id, team_id, or involving caller
        try {
            $qReq = $db->prepare('
                SELECT sender_id, receiver_id FROM rider_connection_requests
                WHERE (team_id = :id OR trip_id = :id2 OR sender_id = :cid1 OR receiver_id = :cid2)
                  AND status = "accepted"
            ');
            $qReq->execute([
                'id' => $tripOrTeamId,
                'id2' => $tripOrTeamId,
                'cid1' => $callerId,
                'cid2' => $callerId
            ]);
            foreach ($qReq->fetchAll(PDO::FETCH_ASSOC) as $row) {
                $ids[] = (int)$row['sender_id'];
                $ids[] = (int)$row['receiver_id'];
            }
        } catch (\Throwable $e) {}

        // 4. Team leader or trip creator
        $entity = $this->resolveTripOrTeam($db, $tripOrTeamId, $callerId);
        if ($entity && !empty($entity['creator_id'])) {
            $ids[] = (int)$entity['creator_id'];
        }

        // 5. Riders actively sharing location for this trip/team ID
        try {
            $qGps = $db->prepare('SELECT DISTINCT user_id FROM trip_rider_locations WHERE (trip_id = :id OR team_id = :id2) AND is_sharing = 1');
            $qGps->execute(['id' => $tripOrTeamId, 'id2' => $tripOrTeamId]);
            foreach ($qGps->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;
        } catch (\Throwable $e) {}

        return array_values(array_unique(array_filter($ids, fn($v) => $v > 0)));
    }

    private function formatMeetingPointRow(?array $mpRow, ?array $entity = null, int $tripId = 0): ?array {
        $geocoding = new \RouteMate\Services\GeocodingService();
        if ($mpRow) {
            $accepted = json_decode((string)($mpRow['accepted_by_json'] ?? '[]'), true);
            if (!is_array($accepted)) $accepted = [];
            $lat = (float)$mpRow['lat'];
            $lng = (float)$mpRow['lng'];
            $rawLabel = trim((string)($mpRow['label'] ?? ''));
            $label = ($rawLabel === '' || $geocoding->isRawCoordinateOrId($rawLabel) || strcasecmp($rawLabel, 'Dropped pin') === 0)
                ? ($geocoding->reverseGeocode($lat, $lng) ?: 'Meeting Point')
                : $rawLabel;
            return [
                'id' => (int)$mpRow['id'],
                'trip_id' => (int)$mpRow['trip_id'],
                'lat' => $lat,
                'lng' => $lng,
                'label' => $label,
                'status' => $mpRow['status'],
                'created_by' => (int)$mpRow['created_by'],
                'suggested_by' => (int)($mpRow['suggested_by'] ?? $mpRow['created_by']),
                'accepted_by' => array_values(array_map('intval', $accepted)),
                'updated_at' => $mpRow['updated_at']
            ];
        }
        if ($entity && !empty($entity['meeting_point']) && $entity['meeting_point_lat'] !== null && $entity['meeting_point_lng'] !== null) {
            $lat = (float)$entity['meeting_point_lat'];
            $lng = (float)$entity['meeting_point_lng'];
            $rawMp = trim((string)$entity['meeting_point']);
            $label = $geocoding->isRawCoordinateOrId($rawMp)
                ? ($geocoding->reverseGeocode($lat, $lng) ?: 'Meeting Point')
                : $rawMp;
            return [
                'id' => 0,
                'trip_id' => $tripId,
                'lat' => $lat,
                'lng' => $lng,
                'label' => $label,
                'status' => 'PENDING',
                'created_by' => (int)$entity['creator_id'],
                'suggested_by' => (int)$entity['creator_id'],
                'accepted_by' => [(int)$entity['creator_id']],
                'updated_at' => date('Y-m-d H:i:s')
            ];
        }
        return null;
    }

    public function updateLocation(int $tripId): void {
        $this->updateLiveLocation($tripId);
    }

    public function updateLiveLocation(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $lat = (float)($input['latitude'] ?? $input['lat'] ?? 0.0);
        $lng = (float)($input['longitude'] ?? $input['lng'] ?? 0.0);
        $speed = (float)($input['speed'] ?? 0.0);
        $bearing = (float)($input['bearing'] ?? $input['heading'] ?? 0.0);
        $accuracy = (float)($input['accuracy'] ?? 0.0);
        $isSharing = isset($input['is_sharing']) ? (int)$input['is_sharing'] : 1;

        if ($lat == 0.0 && $lng == 0.0 || !is_finite($lat) || !is_finite($lng) || abs($lat) > 90.0 || abs($lng) > 180.0) {
            Response::error('Invalid GPS coordinates', 422);
        }

        $db = Database::getConnection();
        try {
            $teamId = null;
            try {
                $tStmt = $db->prepare('SELECT id FROM teams WHERE id = :id LIMIT 1');
                $tStmt->execute(['id' => $tripId]);
                if ($tStmt->fetch()) {
                    $teamId = $tripId;
                }
            } catch (\Throwable $ignored) {}

            $stmt = $db->prepare('
                INSERT INTO trip_rider_locations
                    (trip_id, team_id, user_id, latitude, longitude, speed, bearing, accuracy, is_sharing, is_online, updated_at)
                VALUES
                    (:trip_id, :team_id, :user_id, :lat, :lng, :speed, :bearing, :accuracy, :is_sharing, 1, NOW())
                ON DUPLICATE KEY UPDATE
                    team_id = COALESCE(VALUES(team_id), team_id),
                    latitude = VALUES(latitude),
                    longitude = VALUES(longitude),
                    speed = VALUES(speed),
                    bearing = VALUES(bearing),
                    accuracy = VALUES(accuracy),
                    is_sharing = VALUES(is_sharing),
                    is_online = 1,
                    updated_at = NOW()
            ');
            $stmt->execute([
                'trip_id' => $tripId,
                'team_id' => $teamId,
                'user_id' => $userId,
                'lat' => $lat,
                'lng' => $lng,
                'speed' => $speed,
                'bearing' => $bearing,
                'accuracy' => $accuracy,
                'is_sharing' => $isSharing
            ]);

            error_log("RouteMateGPS: Location update for User #{$userId} on Trip/Team #{$tripId} at ({$lat}, {$lng}) speed={$speed} bearing={$bearing}");

            Response::success(['trip_id' => $tripId, 'user_id' => $userId, 'updated' => true], 'Live location updated successfully');
        } catch (\Exception $e) {
            Response::error('Failed to update live location: ' . $e->getMessage(), 500);
        }
    }

    public function getLiveLocations(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $callerId = (int)$user['id'];
        $db = Database::getConnection();

        $entity = $this->resolveTripOrTeam($db, $tripId, $callerId);
        if (!$entity) {
            $entity = [
                'id' => $tripId,
                'creator_id' => $callerId,
                'title' => 'RouteMate Ride',
                'destination' => '',
                'starting_point' => '',
                'meeting_point' => '',
                'meeting_point_lat' => null,
                'meeting_point_lng' => null,
                'trip_phase' => 'PLANNING',
                'source_table' => 'trips'
            ];
        }

        $mpStmt = $db->prepare('SELECT id, trip_id, lat, lng, label, status, created_by, suggested_by, accepted_by_json, updated_at FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
        $mpStmt->execute(['trip_id' => $tripId]);
        $mpRow = $mpStmt->fetch(PDO::FETCH_ASSOC) ?: null;
        $meetingPointData = $this->formatMeetingPointRow($mpRow, $entity, $tripId);

        $authorizedIds = $this->getConnectedUserIds($db, $tripId, $callerId, false);
        $connectedIds = array_values(array_unique(array_merge([$callerId], $authorizedIds)));
        $placeholders = implode(',', array_fill(0, count($connectedIds), '?'));

        // Fetch latest active/recent live location row strictly for this trip/team and its connected riders
        $sql = "
            SELECT l.user_id, l.latitude, l.longitude, l.speed, l.bearing, l.accuracy, l.is_sharing, l.updated_at,
                   u.full_name AS user_name, u.avatar_url AS user_avatar,
                   p.motorcycle_brand_model,
                   (l.updated_at >= NOW() - INTERVAL 30 SECOND) AS is_online,
                   TIMESTAMPDIFF(SECOND, l.updated_at, NOW()) AS updated_seconds_ago
            FROM trip_rider_locations l
            JOIN users u ON l.user_id = u.id
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE (l.trip_id = ? OR l.team_id = ? OR l.user_id IN ($placeholders))
              AND l.is_sharing = 1
              AND l.updated_at >= NOW() - INTERVAL 1800 SECOND
            ORDER BY l.updated_at DESC, l.id DESC
        ";
        $params = array_merge([$tripId, $tripId], $connectedIds);
        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $rawRiders = $stmt->fetchAll(PDO::FETCH_ASSOC);
        $ridersById = [];
        foreach ($rawRiders as $row) {
            $uid = (int)$row['user_id'];
            if (!isset($ridersById[$uid])) {
                $ridersById[$uid] = $row;
            }
        }
        $riders = array_values($ridersById);

        error_log("RouteMateGPS: getLiveLocations for Trip #{$tripId} (caller #{$callerId}) returned " . count($riders) . " riders");

        $geocoding = new \RouteMate\Services\GeocodingService();
        $cleanDest = $geocoding->sanitizePlaceLabel((string)($entity['destination'] ?? ''), \RouteMate\Services\GeocodingService::UNAVAILABLE_DEST_FALLBACK);
        $cleanStart = $geocoding->sanitizePlaceLabel((string)($entity['starting_point'] ?? ''), \RouteMate\Services\GeocodingService::UNAVAILABLE_START_FALLBACK);

        $startGeo = $geocoding->geocode($cleanStart);
        $destGeo = $geocoding->geocode($cleanDest);

        Response::success([
            'trip_id' => $tripId,
            'creator_id' => (int)$entity['creator_id'],
            'connected_rider_count' => max(count($connectedIds), count($riders)),
            'title' => (string)($entity['title'] ?? 'RouteMate Ride'),
            'destination' => $cleanDest,
            'starting_point' => $cleanStart,
            'start_lat' => $startGeo ? (float)$startGeo['lat'] : null,
            'start_lng' => $startGeo ? (float)$startGeo['lon'] : null,
            'dest_lat' => $destGeo ? (float)$destGeo['lat'] : null,
            'dest_lng' => $destGeo ? (float)$destGeo['lon'] : null,
            'trip_phase' => (string)($entity['trip_phase'] ?? 'PLANNING'),
            'meeting_point_data' => $meetingPointData,
            'riders' => array_map(function($r) {
                return [
                    'user_id' => (int)$r['user_id'],
                    'user_name' => (string)$r['user_name'],
                    'user_avatar' => !empty($r['user_avatar']) ? (string)$r['user_avatar'] : 'ic_avatar_1',
                    'motorcycle' => !empty($r['motorcycle_brand_model']) ? (string)$r['motorcycle_brand_model'] : 'Motorcycle',
                    'latitude' => (float)$r['latitude'],
                    'longitude' => (float)$r['longitude'],
                    'speed' => (float)$r['speed'],
                    'bearing' => (float)$r['bearing'],
                    'accuracy' => (float)$r['accuracy'],
                    'is_sharing' => (bool)$r['is_sharing'],
                    'is_online' => (bool)$r['is_online'],
                    'updated_at' => (string)$r['updated_at'],
                    'updated_seconds_ago' => (int)$r['updated_seconds_ago']
                ];
            }, $riders)
        ], 'Live rider locations retrieved');
    }
}

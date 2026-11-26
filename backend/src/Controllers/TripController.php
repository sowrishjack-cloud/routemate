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
                'dates' => $dates ?: 'Upcoming weekend',
                'distance' => $distance,
                'duration' => $duration,
                'budget' => $budget,
                'meeting_point' => $meetingPoint,
                'level_required' => $levelRequired,
                'description' => $description ?: "Ride to {$destination} organized by {$user['full_name']}.",
                'max_capacity' => $maxCapacity
            ]);

            $newTripId = (int)$db->lastInsertId();

            // Mirror into teams table so it appears on Teams screen & Riders screen
            try {
                $teamMirror = $db->prepare('
                    INSERT INTO teams (
                        leader_id, name, destination, starting_point, route_itinerary, dates,
                        distance, duration, budget, members, target, level_required,
                        description, meeting_point, status
                    ) VALUES (
                        :leader_id, :name, :destination, :starting_point, :route, :dates,
                        :distance, :duration, :budget, 1, :target, :level_required,
                        :description, :meeting_point, "open"
                    )
                ');
                $teamMirror->execute([
                    'leader_id' => $userId,
                    'name' => $title,
                    'destination' => $destination,
                    'starting_point' => $startingPoint,
                    'route' => "{$startingPoint} - {$destination}",
                    'dates' => $dates ?: 'Upcoming weekend',
                    'distance' => $distance,
                    'duration' => $duration,
                    'budget' => $budget,
                    'target' => $maxCapacity,
                    'level_required' => $levelRequired,
                    'description' => $description ?: "Ride to {$destination} organized by {$user['full_name']}.",
                    'meeting_point' => $meetingPoint
                ]);
                $mirrorTeamId = (int)$db->lastInsertId();
                $tmStmt = $db->prepare('INSERT INTO team_members (team_id, user_id, role, status) VALUES (:tid, :uid, "leader", "approved")');
                $tmStmt->execute(['tid' => $mirrorTeamId, 'uid' => $userId]);
            } catch (\Throwable $mErr) {
                // Ignore mirror failure if table conflict
            }

            $this->show($newTripId);

        } catch (\Exception $e) {
            Response::error('Failed to create trip: ' . $e->getMessage(), 500);
        }
    }

    public function update(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();

        // Check trip exists and verify ownership
        $stmt = $db->prepare('SELECT id, creator_id FROM trips WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $trip = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$trip) {
            Response::error('Trip not found', 404);
        }

        if ((int)$trip['creator_id'] !== $userId) {
            Response::error('Unauthorized: You can only edit trips you created', 403);
        }

        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        try {
            $updateStmt = $db->prepare('
                UPDATE trips SET
                    title = COALESCE(:title, title),
                    destination = COALESCE(:destination, destination),
                    starting_point = COALESCE(:starting_point, starting_point),
                    dates = COALESCE(:dates, dates),
                    budget = COALESCE(:budget, budget),
                    distance = COALESCE(:distance, distance),
                    duration = COALESCE(:duration, duration),
                    meeting_point = COALESCE(:meeting_point, meeting_point),
                    level_required = COALESCE(:level_required, level_required),
                    description = COALESCE(:description, description),
                    status = COALESCE(:status, status)
                WHERE id = :id
            ');

            $updateStmt->execute([
                'title' => !empty($input['title']) ? trim((string)$input['title']) : null,
                'destination' => !empty($input['destination']) ? trim((string)$input['destination']) : null,
                'starting_point' => !empty($input['starting_point']) ? trim((string)$input['starting_point']) : null,
                'dates' => !empty($input['dates']) ? trim((string)$input['dates']) : null,
                'budget' => isset($input['budget']) ? (int)$input['budget'] : null,
                'distance' => !empty($input['distance']) ? trim((string)$input['distance']) : null,
                'duration' => !empty($input['duration']) ? trim((string)$input['duration']) : null,
                'meeting_point' => !empty($input['meeting_point']) ? trim((string)$input['meeting_point']) : null,
                'level_required' => !empty($input['level_required']) ? trim((string)$input['level_required']) : null,
                'description' => !empty($input['description']) ? trim((string)$input['description']) : null,
                'status' => !empty($input['status']) ? trim((string)$input['status']) : null,
                'id' => $id
            ]);

            $this->show($id);

        } catch (\Exception $e) {
            Response::error('Failed to update trip: ' . $e->getMessage(), 500);
        }
    }

    public function delete(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT id, creator_id, title FROM trips WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $trip = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$trip) {
            Response::error('Trip not found', 404);
        }

        if ((int)$trip['creator_id'] !== $userId) {
            Response::error('Unauthorized: You can only delete trips you created', 403);
        }

        try {
            $deleteStmt = $db->prepare('DELETE FROM trips WHERE id = :id');
            $deleteStmt->execute(['id' => $id]);

            Response::success([
                'trip_id' => $id,
                'title' => $trip['title'],
                'deleted' => true
            ], 'Trip deleted successfully');

        } catch (\Exception $e) {
            Response::error('Failed to delete trip: ' . $e->getMessage(), 500);
        }
    }

    public function requestJoin(int $id): void {
        $user = AuthMiddleware::authenticate(true);
        if (!$user) {
            $db = Database::getConnection();
            $stmt = $db->query('SELECT id, email, full_name, avatar_url FROM users WHERE id = 1 LIMIT 1');
            $user = $stmt->fetch(PDO::FETCH_ASSOC);
        }
        $userId = (int)($user['id'] ?? 1);

        $db = Database::getConnection();

        // Check if trip exists
        $stmt = $db->prepare('SELECT id, current_joined, max_capacity, status, title, creator_id FROM trips WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $trip = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$trip) {
            Response::error('Trip not found', 404);
        }

        if ((int)$trip['creator_id'] === $userId) {
            Response::error('You cannot join your own trip as a participant', 400);
        }

        if ($trip['status'] === 'full' || (int)$trip['current_joined'] >= (int)$trip['max_capacity']) {
            Response::error('This trip has already reached maximum rider capacity', 400);
        }

        // Check if user already requested
        $checkStmt = $db->prepare('SELECT id, status FROM trip_requests WHERE trip_id = :trip_id AND user_id = :user_id LIMIT 1');
        $checkStmt->execute(['trip_id' => $id, 'user_id' => $userId]);
        $existing = $checkStmt->fetch(PDO::FETCH_ASSOC);

        if ($existing) {
            Response::success([
                'status' => $existing['status'],
                'already_requested' => true
            ], 'You have already requested to join this ride');
            return;
        }

        try {
            $insertStmt = $db->prepare('
                INSERT INTO trip_requests (trip_id, user_id, status, message)
                VALUES (:trip_id, :user_id, "pending", "I would like to join your ride!")
            ');
            $insertStmt->execute([
                'trip_id' => $id,
                'user_id' => $userId
            ]);

            // Also insert into rider_connection_requests so it displays on Incoming Ride Requests screen
            $tripFull = $db->prepare('SELECT * FROM trips WHERE id = :id LIMIT 1');
            $tripFull->execute(['id' => $id]);
            $tData = $tripFull->fetch(PDO::FETCH_ASSOC) ?: $trip;

            $insConn = $db->prepare('
                INSERT INTO rider_connection_requests (
                    sender_id, receiver_id, trip_id, start_location, destination,
                    travel_date, proposed_budget, message, status, meeting_point,
                    meeting_point_lat, meeting_point_lng, created_at
                ) VALUES (
                    :sender_id, :receiver_id, :trip_id, :start_location, :destination,
                    :travel_date, :proposed_budget, :message, "pending", :meeting_point,
                    :meeting_point_lat, :meeting_point_lng, NOW()
                )
            ');
            $insConn->execute([
                'sender_id' => $userId,
                'receiver_id' => (int)$trip['creator_id'],
                'trip_id' => $id,
                'start_location' => !empty($tData['starting_point']) ? $tData['starting_point'] : 'Chennai',
                'destination' => !empty($tData['destination']) ? $tData['destination'] : ($tData['title'] ?? 'Scenic Route'),
                'travel_date' => !empty($tData['dates']) ? $tData['dates'] : 'Upcoming Weekend',
                'proposed_budget' => (int)($tData['budget'] ?? 3000),
                'message' => 'I would like to join your ride!',
                'meeting_point' => $tData['meeting_point'] ?? null,
                'meeting_point_lat' => $tData['meeting_point_lat'] ?? null,
                'meeting_point_lng' => $tData['meeting_point_lng'] ?? null
            ]);

            // Create notification for trip host
            $notifStmt = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:creator_id, "New Ride Join Request", :msg, "ride_invite")
            ');
            $notifStmt->execute([
                'creator_id' => (int)$trip['creator_id'],
                'msg' => "{$user['full_name']} has requested to join your trip: {$trip['title']}."
            ]);

            Response::success([
                'trip_id' => $id,
                'status' => 'pending',
                'already_requested' => true
            ], 'Join request submitted successfully to the ride creator', 201);

        } catch (\Exception $e) {
            Response::error('Could not submit join request: ' . $e->getMessage(), 500);
        }
    }

    public function checkStatus(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $stmt = $db->prepare('SELECT status FROM trip_requests WHERE trip_id = :trip_id AND user_id = :user_id LIMIT 1');
        $stmt->execute(['trip_id' => $id, 'user_id' => $userId]);
        $req = $stmt->fetch(PDO::FETCH_ASSOC);

        Response::success([
            'is_requested' => !empty($req),
            'status' => $req ? $req['status'] : null
        ]);
    }

    private function resolveTripOrTeam(PDO $db, int $id): ?array {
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

        // 1. Riders actively sharing or recently on this trip_id
        $q1 = $db->prepare('SELECT DISTINCT user_id FROM trip_rider_locations WHERE trip_id = :id');
        $q1->execute(['id' => $tripOrTeamId]);
        foreach ($q1->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;

        // 2. Approved team members (if id corresponds to a team)
        $q2 = $db->prepare('SELECT DISTINCT user_id FROM team_members WHERE team_id = :id AND status = "approved"');
        $q2->execute(['id' => $tripOrTeamId]);
        foreach ($q2->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;

        // 3. Accepted trip_requests
        $q3 = $db->prepare('SELECT DISTINCT user_id FROM trip_requests WHERE trip_id = :id AND status = "accepted"');
        $q3->execute(['id' => $tripOrTeamId]);
        foreach ($q3->fetchAll(PDO::FETCH_COLUMN) as $uid) $ids[] = (int)$uid;

        // 4. Accepted rider_connection_requests for this team_id or trip_id
        $q4 = $db->prepare('SELECT sender_id, receiver_id FROM rider_connection_requests WHERE (team_id = :id OR trip_id = :id2) AND status = "accepted"');
        $q4->execute(['id' => $tripOrTeamId, 'id2' => $tripOrTeamId]);
        foreach ($q4->fetchAll(PDO::FETCH_ASSOC) as $row) {
            $ids[] = (int)$row['sender_id'];
            $ids[] = (int)$row['receiver_id'];
        }

        // 5. Team leader or trip creator
        $entity = $this->resolveTripOrTeam($db, $tripOrTeamId);
        if ($entity && !empty($entity['creator_id'])) {
            $ids[] = (int)$entity['creator_id'];
        }

        return array_values(array_unique(array_filter($ids, fn($v) => $v > 0)));
    }

    private function formatMeetingPointRow(?array $mpRow, ?array $entity = null, int $tripId = 0): ?array {
        if ($mpRow) {
            $accepted = json_decode((string)($mpRow['accepted_by_json'] ?? '[]'), true);
            if (!is_array($accepted)) $accepted = [];
            return [
                'id' => (int)$mpRow['id'],
                'trip_id' => (int)$mpRow['trip_id'],
                'lat' => (float)$mpRow['lat'],
                'lng' => (float)$mpRow['lng'],
                'label' => $mpRow['label'],
                'status' => $mpRow['status'],
                'created_by' => (int)$mpRow['created_by'],
                'suggested_by' => (int)($mpRow['suggested_by'] ?? $mpRow['created_by']),
                'accepted_by' => array_values(array_map('intval', $accepted)),
                'updated_at' => $mpRow['updated_at']
            ];
        }
        if ($entity && !empty($entity['meeting_point']) && $entity['meeting_point_lat'] !== null && $entity['meeting_point_lng'] !== null) {
            return [
                'id' => 0,
                'trip_id' => $tripId,
                'lat' => (float)$entity['meeting_point_lat'],
                'lng' => (float)$entity['meeting_point_lng'],
                'label' => $entity['meeting_point'],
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

        if ($lat == 0.0 && $lng == 0.0) {
            Response::error('Invalid GPS coordinates', 422);
        }

        $db = Database::getConnection();
        try {
            $stmt = $db->prepare('
                INSERT INTO trip_rider_locations
                    (trip_id, user_id, latitude, longitude, speed, bearing, accuracy, is_sharing, is_online, updated_at)
                VALUES
                    (:trip_id, :user_id, :lat, :lng, :speed, :bearing, :accuracy, :is_sharing, 1, NOW())
                ON DUPLICATE KEY UPDATE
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
                'user_id' => $userId,
                'lat' => $lat,
                'lng' => $lng,
                'speed' => $speed,
                'bearing' => $bearing,
                'accuracy' => $accuracy,
                'is_sharing' => $isSharing
            ]);

            Response::success(['trip_id' => $tripId, 'user_id' => $userId, 'updated' => true], 'Live location updated successfully');
        } catch (\Exception $e) {
            Response::error('Failed to update live location: ' . $e->getMessage(), 500);
        }
    }

    public function getLiveLocations(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $callerId = (int)$user['id'];
        $db = Database::getConnection();

        $entity = $this->resolveTripOrTeam($db, $tripId);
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
        if (!empty($authorizedIds) && !in_array($callerId, $authorizedIds, true)) {
            Response::error('Unauthorized: You are not a member of this team or trip.', 403);
        }
        $connectedIds = array_values(array_unique(array_merge([$callerId], $authorizedIds)));
        $placeholders = implode(',', array_fill(0, count($connectedIds), '?'));

        // Fetch latest live location row for every rider on this trip OR connected to this group
        $sql = "
            SELECT l.user_id, l.latitude, l.longitude, l.speed, l.bearing, l.accuracy, l.is_sharing, l.updated_at,
                   u.full_name AS user_name, u.avatar_url AS user_avatar,
                   (l.updated_at >= NOW() - INTERVAL 30 SECOND) AS is_online,
                   TIMESTAMPDIFF(SECOND, l.updated_at, NOW()) AS updated_seconds_ago
            FROM trip_rider_locations l
            JOIN users u ON l.user_id = u.id
            INNER JOIN (
                SELECT user_id, MAX(updated_at) AS max_upd
                FROM trip_rider_locations
                WHERE (trip_id = ? OR user_id IN ($placeholders))
                  AND is_sharing = 1
                GROUP BY user_id
            ) latest ON l.user_id = latest.user_id AND l.updated_at = latest.max_upd
            ORDER BY l.updated_at DESC
        ";
        $params = array_merge([$tripId], $connectedIds);
        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $riders = $stmt->fetchAll(PDO::FETCH_ASSOC);

        Response::success([
            'trip_id' => $tripId,
            'creator_id' => (int)$entity['creator_id'],
            'connected_rider_count' => count($connectedIds),
            'title' => $entity['title'],
            'destination' => $entity['destination'],
            'starting_point' => $entity['starting_point'],
            'meeting_point' => $entity['meeting_point'],
            'trip_phase' => $entity['trip_phase'] ?? 'PLANNING',
            'meeting_point_data' => $meetingPointData,
            'riders' => array_map(function($r) {
                $secsAgo = max(0, (int)$r['updated_seconds_ago']);
                return [
                    'user_id' => (int)$r['user_id'],
                    'user_name' => $r['user_name'],
                    'user_avatar' => $r['user_avatar'] ?? 'ic_avatar_1',
                    'latitude' => (float)$r['latitude'],
                    'longitude' => (float)$r['longitude'],
                    'speed' => (float)$r['speed'],
                    'bearing' => (float)$r['bearing'],
                    'heading' => (float)$r['bearing'],
                    'accuracy' => (float)$r['accuracy'],
                    'is_sharing' => (bool)$r['is_sharing'],
                    'is_online' => $secsAgo <= 30,
                    'updated_at' => $r['updated_at'],
                    'updated_seconds_ago' => $secsAgo
                ];
            }, $riders)
        ], 'Live rider locations retrieved');
    }

    public function stopSharing(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();
        $stmt = $db->prepare('UPDATE trip_rider_locations SET is_sharing = 0, is_online = 0 WHERE trip_id = :trip_id AND user_id = :user_id');
        $stmt->execute(['trip_id' => $tripId, 'user_id' => $userId]);

        Response::success(['trip_id' => $tripId, 'sharing_stopped' => true], 'Stopped location sharing');
    }

    public function getMeetingPoint(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $db = Database::getConnection();

        $entity = $this->resolveTripOrTeam($db, $tripId);
        if (!$entity) {
            Response::success([
                'trip_id' => $tripId,
                'creator_id' => (int)$user['id'],
                'trip_phase' => 'PLANNING',
                'meeting_point' => null
            ], 'Meeting point retrieved');
            return;
        }

        $mpStmt = $db->prepare('SELECT id, trip_id, lat, lng, label, status, created_by, suggested_by, accepted_by_json, updated_at FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
        $mpStmt->execute(['trip_id' => $tripId]);
        $mpRow = $mpStmt->fetch(PDO::FETCH_ASSOC) ?: null;

        Response::success([
            'trip_id' => $tripId,
            'creator_id' => (int)$entity['creator_id'],
            'trip_phase' => $entity['trip_phase'] ?? 'PLANNING',
            'meeting_point' => $this->formatMeetingPointRow($mpRow, $entity, $tripId)
        ], 'Meeting point retrieved');
    }

    public function updateMeetingPoint(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        $db = Database::getConnection();
        $entity = $this->resolveTripOrTeam($db, $tripId);
        $currentPhase = $entity ? (string)($entity['trip_phase'] ?? 'PLANNING') : 'PLANNING';

        if (in_array($currentPhase, ['TO_DESTINATION', 'COMPLETED'], true)) {
            Response::error('Meeting point cannot be modified after the main leg to destination has started.', 409);
        }

        $existingStmt = $db->prepare('SELECT id, lat, lng, label, status, created_by, suggested_by, accepted_by_json FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
        $existingStmt->execute(['trip_id' => $tripId]);
        $existing = $existingStmt->fetch(PDO::FETCH_ASSOC);

        $rawLegacy = trim((string)($input['meeting_point'] ?? ''));
        $label = trim((string)($input['label'] ?? ''));
        $lat = isset($input['lat']) ? (float)$input['lat'] : (isset($input['latitude']) ? (float)$input['latitude'] : null);
        $lng = isset($input['lng']) ? (float)$input['lng'] : (isset($input['longitude']) ? (float)$input['longitude'] : null);

        if ($label === '' && $rawLegacy !== '') {
            if (strpos($rawLegacy, '|') !== false) {
                [$lblPart, $coordPart] = explode('|', $rawLegacy, 2);
                $label = trim($lblPart);
                $coords = explode(',', $coordPart);
                if (count($coords) === 2 && $lat === null && $lng === null) {
                    $lat = (float)trim($coords[0]);
                    $lng = (float)trim($coords[1]);
                }
            } else {
                $label = $rawLegacy;
            }
        }

        if ($label === '' && $existing) $label = $existing['label'];
        if ($label === '') $label = 'Dropped pin';
        if ($lat === null && $existing) $lat = (float)$existing['lat'];
        if ($lng === null && $existing) $lng = (float)$existing['lng'];

        if ($lat === null || $lng === null || ($lat === 0.0 && $lng === 0.0)) {
            Response::error('Valid latitude and longitude are required for the meeting point.', 422);
        }

        $requestedStatus = strtoupper(trim((string)($input['status'] ?? '')));
        if (!in_array($requestedStatus, ['PENDING', 'CONFIRMED'], true)) {
            $requestedStatus = $existing ? (string)$existing['status'] : 'PENDING';
        }

        $moved = $existing && (abs((float)$existing['lat'] - $lat) > 0.0001 || abs((float)$existing['lng'] - $lng) > 0.0001);
        $acceptedBy = $existing ? (json_decode((string)($existing['accepted_by_json'] ?? '[]'), true) ?: []) : [];
        if (!$existing || $moved) {
            $acceptedBy = [$userId];
            if ($requestedStatus !== 'CONFIRMED') {
                $requestedStatus = 'PENDING';
            }
        } elseif (!in_array($userId, $acceptedBy, true)) {
            $acceptedBy[] = $userId;
        }

        $createdBy = $existing ? (int)$existing['created_by'] : $userId;
        $suggestedBy = (!$existing || $moved) ? $userId : (int)($existing['suggested_by'] ?? $createdBy);

        $upsertStmt = $db->prepare('
            INSERT INTO trip_meeting_points (trip_id, lat, lng, label, status, created_by, suggested_by, accepted_by_json)
            VALUES (:trip_id, :lat, :lng, :label, :status, :created_by, :suggested_by, :accepted_by_json)
            ON DUPLICATE KEY UPDATE
                lat = VALUES(lat),
                lng = VALUES(lng),
                label = VALUES(label),
                status = VALUES(status),
                suggested_by = VALUES(suggested_by),
                accepted_by_json = VALUES(accepted_by_json),
                updated_at = CURRENT_TIMESTAMP
        ');
        $upsertStmt->execute([
            'trip_id' => $tripId,
            'lat' => $lat,
            'lng' => $lng,
            'label' => $label,
            'status' => $requestedStatus,
            'created_by' => $createdBy,
            'suggested_by' => $suggestedBy,
            'accepted_by_json' => json_encode(array_values(array_unique(array_map('intval', $acceptedBy))))
        ]);

        $newPhase = ($currentPhase === 'PLANNING') ? 'TO_MEETING_POINT' : $currentPhase;
        if ($entity) {
            $tbl = $entity['source_table'] === 'teams' ? 'teams' : 'trips';
            $upd = $db->prepare("UPDATE {$tbl} SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng, trip_phase = :phase WHERE id = :id");
            $upd->execute(['mp' => $label, 'lat' => $lat, 'lng' => $lng, 'phase' => $newPhase, 'id' => $tripId]);
        }

        $fetchStmt = $db->prepare('SELECT id, trip_id, lat, lng, label, status, created_by, suggested_by, accepted_by_json, updated_at FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
        $fetchStmt->execute(['trip_id' => $tripId]);
        $saved = $fetchStmt->fetch(PDO::FETCH_ASSOC);

        $out = $this->formatMeetingPointRow($saved, $entity, $tripId);
        $out['trip_phase'] = $newPhase;
        Response::success($out, 'Meeting point saved');
    }

    public function respondToMeetingPoint(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $action = strtolower(trim((string)($input['action'] ?? 'accept')));

        $db = Database::getConnection();
        $mpStmt = $db->prepare('SELECT * FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
        $mpStmt->execute(['trip_id' => $tripId]);
        $mp = $mpStmt->fetch(PDO::FETCH_ASSOC);

        if (!$mp) {
            Response::error('No meeting point set for this trip.', 404);
        }

        $acceptedBy = json_decode((string)($mp['accepted_by_json'] ?? '[]'), true);
        if (!is_array($acceptedBy)) $acceptedBy = [];
        $acceptedBy = array_values(array_unique(array_map('intval', $acceptedBy)));

        $connectedIds = $this->getConnectedUserIds($db, $tripId, $userId);
        $newStatus = $mp['status'];

        if ($action === 'accept') {
            if (!in_array($userId, $acceptedBy, true)) {
                $acceptedBy[] = $userId;
            }
            $allAccepted = count(array_diff($connectedIds, $acceptedBy)) === 0;
            if ($allAccepted) {
                $newStatus = 'CONFIRMED';
            }
        } else {
            $acceptedBy = array_values(array_filter($acceptedBy, fn($id) => $id !== $userId));
            $newStatus = 'PENDING';
        }

        $upd = $db->prepare('UPDATE trip_meeting_points SET accepted_by_json = :acc, status = :st WHERE trip_id = :trip_id');
        $upd->execute([
            'acc' => json_encode($acceptedBy),
            'st' => $newStatus,
            'trip_id' => $tripId
        ]);

        $mp['accepted_by_json'] = json_encode($acceptedBy);
        $mp['status'] = $newStatus;
        $out = $this->formatMeetingPointRow($mp, null, $tripId);
        Response::success($out, $newStatus === 'CONFIRMED' ? 'Meeting point confirmed by all riders' : 'Vote recorded');
    }

    public function deleteMeetingPoint(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $db = Database::getConnection();

        $entity = $this->resolveTripOrTeam($db, $tripId);
        $currentPhase = $entity ? (string)($entity['trip_phase'] ?? 'PLANNING') : 'PLANNING';
        if (in_array($currentPhase, ['TO_DESTINATION', 'COMPLETED'], true)) {
            Response::error('Cannot clear meeting point after the trip to destination has started.', 409);
        }

        $delStmt = $db->prepare('DELETE FROM trip_meeting_points WHERE trip_id = :trip_id');
        $delStmt->execute(['trip_id' => $tripId]);

        if ($entity) {
            $tbl = $entity['source_table'] === 'teams' ? 'teams' : 'trips';
            $updTrip = $db->prepare("UPDATE {$tbl} SET meeting_point = '', meeting_point_lat = NULL, meeting_point_lng = NULL, trip_phase = 'PLANNING' WHERE id = :id");
            $updTrip->execute(['id' => $tripId]);
        }

        Response::success([
            'trip_id' => $tripId,
            'cleared' => true,
            'trip_phase' => 'PLANNING'
        ], 'Meeting point cleared');
    }

    public function updateTripPhase(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $requestedPhase = strtoupper(trim((string)($input['phase'] ?? $input['trip_phase'] ?? '')));
        $force = (bool)($input['force'] ?? false);

        $validPhases = ['PLANNING', 'TO_MEETING_POINT', 'TO_DESTINATION', 'COMPLETED'];
        if (!in_array($requestedPhase, $validPhases, true)) {
            Response::error('Invalid trip phase. Allowed: PLANNING, TO_MEETING_POINT, TO_DESTINATION, COMPLETED', 422);
        }

        $db = Database::getConnection();
        $entity = $this->resolveTripOrTeam($db, $tripId);
        $currentPhase = $entity ? (string)($entity['trip_phase'] ?? 'PLANNING') : 'PLANNING';

        if ($currentPhase === $requestedPhase) {
            Response::success([
                'trip_id' => $tripId,
                'trip_phase' => $currentPhase,
                'already_in_phase' => true
            ], 'Trip is already in phase ' . $currentPhase);
            return;
        }

        // Guard: do not auto-start TO_DESTINATION while meeting point is PENDING unless forced
        if ($requestedPhase === 'TO_DESTINATION' && !$force) {
            $mpStmt = $db->prepare('SELECT status FROM trip_meeting_points WHERE trip_id = :trip_id LIMIT 1');
            $mpStmt->execute(['trip_id' => $tripId]);
            $mpStatus = $mpStmt->fetchColumn();
            if ($mpStatus === 'PENDING') {
                Response::error('Meeting point is still Pending. Confirm it or tap Start Trip to Destination.', 409);
            }
        }

        $order = ['PLANNING' => 0, 'TO_MEETING_POINT' => 1, 'TO_DESTINATION' => 2, 'COMPLETED' => 3];
        if ($order[$requestedPhase] < $order[$currentPhase] && $currentPhase !== 'PLANNING' && !$force) {
            Response::error("Invalid phase transition from {$currentPhase} to {$requestedPhase}", 409);
        }

        if ($entity) {
            $tbl = $entity['source_table'] === 'teams' ? 'teams' : 'trips';
            $updStmt = $db->prepare("UPDATE {$tbl} SET trip_phase = :phase WHERE id = :id");
            $updStmt->execute(['phase' => $requestedPhase, 'id' => $tripId]);
        }

        Response::success([
            'trip_id' => $tripId,
            'previous_phase' => $currentPhase,
            'trip_phase' => $requestedPhase,
            'already_in_phase' => false
        ], 'Trip phase updated to ' . $requestedPhase);
    }
}

<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class TeamController {
    public function index(): void {
        $db = Database::getConnection();

        $stmt = $db->query('
            SELECT t.id, 
                   t.name, 
                   t.destination, 
                   t.dates, 
                   t.route_itinerary AS route, 
                   t.budget, 
                   COALESCE((SELECT COUNT(DISTINCT tm.user_id) FROM team_members tm WHERE tm.team_id = t.id AND tm.status = "approved"), t.members) AS members, 
                   t.target, 
                   t.level_required AS level, 
                   t.description,
                   t.starting_point AS startingPoint,
                   t.distance, 
                   t.duration, 
                   t.meeting_point AS meetingPoint,
                   t.status,
                   t.leader_id,
                   u.full_name AS leader_name,
                   u.avatar_url AS leader_avatar,
                   u.is_verified AS leader_is_verified
            FROM teams t
            JOIN users u ON t.leader_id = u.id
            ORDER BY t.id DESC
        ');
        $teams = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $formatted = array_map(function($team) {
            return [
                'id' => (string)($team['id'] ?? '1'),
                'name' => !empty($team['name']) ? (string)$team['name'] : 'Riding Crew',
                'destination' => !empty($team['destination']) ? (string)$team['destination'] : 'Scenic Route',
                'dates' => !empty($team['dates']) ? (string)$team['dates'] : 'Upcoming',
                'route' => !empty($team['route']) ? (string)$team['route'] : 'Scenic Highway',
                'budget' => (int)($team['budget'] ?? 2500),
                'members' => (int)($team['members'] ?? 1),
                'target' => (int)($team['target'] ?? 6),
                'level' => !empty($team['level']) ? (string)$team['level'] : 'All levels',
                'description' => (string)($team['description'] ?? 'Join our motorcycle riding crew.'),
                'startingPoint' => !empty($team['startingPoint']) ? (string)$team['startingPoint'] : 'Bengaluru',
                'distance' => !empty($team['distance']) ? (string)$team['distance'] : '160 km',
                'duration' => !empty($team['duration']) ? (string)$team['duration'] : '3.5 hrs',
                'meetingPoint' => !empty($team['meetingPoint']) ? (string)$team['meetingPoint'] : 'Silk Board Flyover, Bengaluru',
                'status' => !empty($team['status']) ? (string)$team['status'] : 'open',
                'leader_id' => (int)($team['leader_id'] ?? 1),
                'leaderName' => (string)($team['leader_name'] ?? 'Rider Leader'),
                'leaderIsVerified' => (bool)($team['leader_is_verified'] ?? false)
            ];
        }, $teams);

        Response::success($formatted, 'Teams retrieved successfully');
    }

    public function show(int $id): void {
        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT t.id, 
                   t.name, 
                   t.destination, 
                   t.dates, 
                   t.route_itinerary AS route, 
                   t.budget, 
                   t.members, 
                   t.target, 
                   t.level_required AS level, 
                   t.description,
                   t.starting_point AS startingPoint,
                   t.distance, 
                   t.duration, 
                   t.meeting_point AS meetingPoint,
                   t.status,
                   t.leader_id,
                   u.full_name AS leader_name,
                   u.email AS leader_email
            FROM teams t
            JOIN users u ON t.leader_id = u.id
            WHERE t.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
        }

        // Fetch team members
        $membersStmt = $db->prepare('
            SELECT tm.id AS member_record_id, tm.role, tm.status, tm.created_at AS joined_at,
                   u.id AS user_id, u.full_name AS name, u.email, u.phone_number AS phone,
                   p.riding_experience, p.motorcycle_brand_model
            FROM team_members tm
            JOIN users u ON tm.user_id = u.id
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE tm.team_id = :team_id AND tm.status = "approved"
            ORDER BY tm.role DESC, tm.id ASC
        ');
        $membersStmt->execute(['team_id' => $id]);
        $members = $membersStmt->fetchAll(PDO::FETCH_ASSOC);

        $formatted = [
            'id' => (string)$team['id'],
            'name' => $team['name'],
            'destination' => $team['destination'],
            'dates' => $team['dates'],
            'route' => $team['route'],
            'budget' => (int)$team['budget'],
            'members' => (int)$team['members'],
            'target' => (int)$team['target'],
            'level' => $team['level'],
            'description' => $team['description'],
            'startingPoint' => $team['startingPoint'],
            'distance' => $team['distance'],
            'duration' => $team['duration'],
            'meetingPoint' => $team['meetingPoint'],
            'status' => $team['status'],
            'leader_id' => (int)$team['leader_id'],
            'leaderName' => $team['leader_name'],
            'members_list' => $members
        ];

        Response::success($formatted, 'Team details');
    }

    public function create(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        $name = trim((string)($input['name'] ?? $input['team_name'] ?? ''));
        $destination = trim((string)($input['destination'] ?? ''));
        $startingPoint = trim((string)($input['starting_point'] ?? $input['start_location'] ?? ''));

        if (empty($name) || empty($destination) || empty($startingPoint)) {
            Response::error('Team name, destination, and starting point are required', 422);
        }

        $dates = trim((string)($input['dates'] ?? ''));
        if (empty($dates) && !empty($input['start_date'])) {
            $dates = $input['start_date'] . (!empty($input['end_date']) ? ' to ' . $input['end_date'] : '');
        }

        $budget = isset($input['budget']) ? (int)$input['budget'] : 2500;
        $target = isset($input['target']) ? (int)$input['target'] : (isset($input['max_members']) ? (int)$input['max_members'] : 6);
        $level = trim((string)($input['level'] ?? $input['level_required'] ?? 'All levels'));
        $route = trim((string)($input['route'] ?? $input['route_itinerary'] ?? "{$startingPoint} - {$destination}"));
        $distance = trim((string)($input['distance'] ?? ''));
        $duration = trim((string)($input['duration'] ?? ''));

        // If distance/duration not provided or default placeholder, calculate using real OSRM road routing
        if (empty($distance) || $distance === '160 km' || $distance === 'Not calculated yet') {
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
            if (empty($distance) || $distance === '160 km') {
                $distance = 'Not calculated yet';
                $duration = 'Not calculated yet';
            }
        }

        $meetingPoint = trim((string)($input['meeting_point'] ?? $startingPoint));
        $description = trim((string)($input['description'] ?? "Looking for riders to join {$name} to {$destination}."));

        $db = Database::getConnection();

        try {
            $db->beginTransaction();

            $insertStmt = $db->prepare('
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

            $insertStmt->execute([
                'leader_id' => $userId,
                'name' => $name,
                'destination' => $destination,
                'starting_point' => $startingPoint,
                'route' => $route,
                'dates' => $dates ?: 'Upcoming weekend',
                'distance' => $distance,
                'duration' => $duration,
                'budget' => $budget,
                'target' => $target,
                'level_required' => $level,
                'description' => $description,
                'meeting_point' => $meetingPoint
            ]);

            $newTeamId = (int)$db->lastInsertId();

            // Insert team leader into team_members table
            $memberStmt = $db->prepare('
                INSERT INTO team_members (team_id, user_id, role, status)
                VALUES (:team_id, :user_id, "leader", "approved")
            ');
            $memberStmt->execute([
                'team_id' => $newTeamId,
                'user_id' => $userId
            ]);

            // Mirror into trips table for Home screen feed consistency
            try {
                $tripMirror = $db->prepare('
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
                $tripMirror->execute([
                    'creator_id' => $userId,
                    'title' => $name,
                    'destination' => $destination,
                    'starting_point' => $startingPoint,
                    'dates' => $dates ?: 'Upcoming weekend',
                    'distance' => $distance,
                    'duration' => $duration,
                    'budget' => $budget,
                    'meeting_point' => $meetingPoint,
                    'level_required' => in_array($level, ['Any', 'Beginner', 'Intermediate', 'Experienced']) ? $level : 'Any',
                    'description' => $description,
                    'max_capacity' => $target
                ]);
            } catch (\Throwable $te) {
                // Ignore if duplicate or trips schema constraint
            }

            $db->commit();

            $this->show($newTeamId);

        } catch (\Exception $e) {
            $db->rollBack();
            Response::error('Failed to create team: ' . $e->getMessage(), 500);
        }
    }

    public function update(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT id, leader_id FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
        }

        if ((int)$team['leader_id'] !== $userId) {
            Response::error('Unauthorized: Only the team leader can modify this team', 403);
        }

        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        try {
            $updateStmt = $db->prepare('
                UPDATE teams SET
                    name = COALESCE(:name, name),
                    destination = COALESCE(:destination, destination),
                    starting_point = COALESCE(:starting_point, starting_point),
                    route_itinerary = COALESCE(:route, route_itinerary),
                    dates = COALESCE(:dates, dates),
                    budget = COALESCE(:budget, budget),
                    target = COALESCE(:target, target),
                    level_required = COALESCE(:level_required, level_required),
                    description = COALESCE(:description, description),
                    meeting_point = COALESCE(:meeting_point, meeting_point),
                    status = COALESCE(:status, status)
                WHERE id = :id
            ');

            $updateStmt->execute([
                'name' => !empty($input['name']) ? trim((string)$input['name']) : null,
                'destination' => !empty($input['destination']) ? trim((string)$input['destination']) : null,
                'starting_point' => !empty($input['starting_point']) ? trim((string)$input['starting_point']) : null,
                'route' => !empty($input['route']) ? trim((string)$input['route']) : null,
                'dates' => !empty($input['dates']) ? trim((string)$input['dates']) : null,
                'budget' => isset($input['budget']) ? (int)$input['budget'] : null,
                'target' => isset($input['target']) ? (int)$input['target'] : null,
                'level_required' => !empty($input['level_required']) ? trim((string)$input['level_required']) : null,
                'description' => !empty($input['description']) ? trim((string)$input['description']) : null,
                'meeting_point' => !empty($input['meeting_point']) ? trim((string)$input['meeting_point']) : null,
                'status' => !empty($input['status']) ? trim((string)$input['status']) : null,
                'id' => $id
            ]);

            $this->show($id);

        } catch (\Exception $e) {
            Response::error('Failed to update team: ' . $e->getMessage(), 500);
        }
    }

    public function members(int $id): void {
        $db = Database::getConnection();

        // Check if team exists
        $teamStmt = $db->prepare('SELECT id, name, leader_id FROM teams WHERE id = :id LIMIT 1');
        $teamStmt->execute(['id' => $id]);
        $team = $teamStmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
        }

        $stmt = $db->prepare('
            SELECT tm.id AS member_id, tm.team_id, tm.user_id, tm.role, tm.status, tm.created_at,
                   u.full_name AS name, u.email, u.phone_number AS phone, u.city_state, u.avatar_url,
                   u.is_verified,
                   p.riding_experience, p.motorcycle_brand_model
            FROM team_members tm
            JOIN users u ON tm.user_id = u.id
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE tm.team_id = :team_id
            ORDER BY tm.role DESC, tm.id ASC
        ');
        $stmt->execute(['team_id' => $id]);
        $members = $stmt->fetchAll(PDO::FETCH_ASSOC);

        Response::success([
            'team_id' => $id,
            'team_name' => $team['name'],
            'total_members' => count($members),
            'members' => $members
        ], 'Team members retrieved');
    }

    public function join(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT * FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
        }

        if ((int)$team['leader_id'] === $userId) {
            Response::error('You are already the leader of this team', 400);
        }

        if ((int)$team['members'] >= (int)$team['target'] || $team['status'] === 'full') {
            Response::error('This team has reached maximum member capacity. No open seats left.', 400);
        }

        // Duplicate-membership check
        $memberStmt = $db->prepare('SELECT id, status FROM team_members WHERE team_id = :team_id AND user_id = :user_id AND status = "approved" LIMIT 1');
        $memberStmt->execute(['team_id' => $id, 'user_id' => $userId]);
        if ($memberStmt->fetch()) {
            Response::error('You are already an approved member of this team', 400);
        }

        // Duplicate-request check in rider_connection_requests or team_join_requests
        $reqStmt = $db->prepare('
            SELECT id, status FROM rider_connection_requests
            WHERE team_id = :team_id AND sender_id = :user_id AND status = "pending"
            LIMIT 1
        ');
        $reqStmt->execute(['team_id' => $id, 'user_id' => $userId]);
        $existingReq = $reqStmt->fetch(PDO::FETCH_ASSOC);

        if ($existingReq) {
            Response::success([
                'join_request_id' => (int)$existingReq['id'],
                'team_id' => $id,
                'status' => 'pending',
                'already_requested' => true,
                'message' => 'You already have a pending join request awaiting team leader approval'
            ], 'You already have a pending join request awaiting team leader approval');
            return;
        }

        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $message = trim((string)($input['message'] ?? "Hi, I'd like to join your team {$team['name']}!"));

        try {
            $db->beginTransaction();

            // 1. Insert into team_join_requests with status 'pending'
            $insertStmt = $db->prepare('
                INSERT INTO team_join_requests (team_id, user_id, message, status)
                VALUES (:team_id, :user_id, :message, "pending")
            ');
            $insertStmt->execute([
                'team_id' => $id,
                'user_id' => $userId,
                'message' => $message
            ]);
            $teamJoinReqId = (int)$db->lastInsertId();

            // 2. Insert into rider_connection_requests with status 'pending'
            $insConn = $db->prepare('
                INSERT INTO rider_connection_requests (
                    sender_id, receiver_id, team_id, start_location, destination,
                    travel_date, proposed_budget, message, status, meeting_point,
                    meeting_point_lat, meeting_point_lng, created_at
                ) VALUES (
                    :sender_id, :receiver_id, :team_id, :start_location, :destination,
                    :travel_date, :proposed_budget, :message, "pending", :meeting_point,
                    :meeting_point_lat, :meeting_point_lng, NOW()
                )
            ');
            $insConn->execute([
                'sender_id' => $userId,
                'receiver_id' => (int)$team['leader_id'],
                'team_id' => $id,
                'start_location' => !empty($team['starting_point']) ? $team['starting_point'] : 'Chennai',
                'destination' => !empty($team['destination']) ? $team['destination'] : 'Highway Corridor',
                'travel_date' => !empty($team['dates']) ? $team['dates'] : 'Upcoming Weekend',
                'proposed_budget' => (int)($team['budget'] ?? 2500),
                'message' => $message,
                'meeting_point' => $team['meeting_point'] ?? null,
                'meeting_point_lat' => $team['meeting_point_lat'] ?? null,
                'meeting_point_lng' => $team['meeting_point_lng'] ?? null
            ]);
            $connReqId = (int)$db->lastInsertId();

            // 3. Notify the team leader (creates real-time notification)
            $notifStmt = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:leader_id, "New Ride Join Request", :msg, "trip_invite")
            ');
            $notifStmt->execute([
                'leader_id' => (int)$team['leader_id'],
                'msg' => "{$user['full_name']} sent a request to join {$team['name']}! Tap to review and accept."
            ]);

            $db->commit();

            Response::success([
                'join_request_id' => $connReqId,
                'team_id' => $id,
                'team_name' => $team['name'],
                'user_id' => $userId,
                'status' => 'pending',
                'already_requested' => true,
                'current_members' => (int)$team['members'],
                'message' => 'Join request sent to the team leader! You will be notified when they approve.'
            ], 'Join request sent to the team leader! Awaiting approval.', 201);

        } catch (\Exception $e) {
            $db->rollBack();
            Response::error('Failed to submit join request: ' . $e->getMessage(), 500);
        }
    }

    /**
     * GET /api/teams/{id}/meeting-point
     * Returns meeting point and coordinates for the team.
     */
    public function getMeetingPoint(int $id): void {
        $db = Database::getConnection();
        $stmt = $db->prepare('SELECT id, name, destination, starting_point, meeting_point, meeting_point_lat, meeting_point_lng, updated_at FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
            return;
        }

        Response::success([
            'team_id' => (int)$team['id'],
            'team_name' => (string)$team['name'],
            'destination' => (string)$team['destination'],
            'starting_point' => (string)$team['starting_point'],
            'meeting_point' => (string)($team['meeting_point'] ?? ''),
            'latitude' => $team['meeting_point_lat'] !== null ? (float)$team['meeting_point_lat'] : null,
            'longitude' => $team['meeting_point_lng'] !== null ? (float)$team['meeting_point_lng'] : null,
            'updated_at' => (string)$team['updated_at']
        ], 'Meeting point retrieved');
    }

    /**
     * PUT/POST /api/teams/{id}/meeting-point
     * Allows team owner or members to update meeting point coordinates and address.
     */
    public function updateMeetingPoint(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?? $_POST;
        $meetingPoint = trim((string)($input['meeting_point'] ?? ''));
        $lat = isset($input['latitude']) && is_numeric($input['latitude']) ? (float)$input['latitude'] : null;
        $lng = isset($input['longitude']) && is_numeric($input['longitude']) ? (float)$input['longitude'] : null;

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT * FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
            return;
        }

        $upd = $db->prepare('UPDATE teams SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng, updated_at = NOW() WHERE id = :id');
        $upd->execute(['mp' => $meetingPoint, 'lat' => $lat, 'lng' => $lng, 'id' => $id]);

        // Also sync meeting point to any rider connection requests linked to this team
        $updConn = $db->prepare('UPDATE rider_connection_requests SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng WHERE team_id = :id');
        $updConn->execute(['mp' => $meetingPoint, 'lat' => $lat, 'lng' => $lng, 'id' => $id]);

        Response::success([
            'team_id' => $id,
            'meeting_point' => $meetingPoint,
            'latitude' => $lat,
            'longitude' => $lng
        ], 'Meeting point updated successfully for all team members');
    }

    /**
     * POST /api/teams/{id}/locations
     * Post current live location coordinates for team riders.
     */
    public function updateLocation(int $id): void {
        $user = AuthMiddleware::authenticate(true);
        $userId = (int)($user['id'] ?? 1);

        $data = json_decode(file_get_contents('php://input'), true) ?? [];
        $lat = (float)($data['latitude'] ?? 0.0);
        $lng = (float)($data['longitude'] ?? 0.0);
        $speed = (float)($data['speed'] ?? 0.0);
        $bearing = (float)($data['bearing'] ?? 0.0);
        $accuracy = (float)($data['accuracy'] ?? 0.0);
        $isSharing = (int)($data['is_sharing'] ?? 1);

        if ($lat == 0.0 && $lng == 0.0) {
            Response::error('Invalid coordinates', 422);
            return;
        }

        $db = Database::getConnection();

        // Check if row already exists for this team and user
        $chk = $db->prepare('SELECT id FROM trip_rider_locations WHERE team_id = :team_id AND user_id = :user_id LIMIT 1');
        $chk->execute(['team_id' => $id, 'user_id' => $userId]);
        $existing = $chk->fetch(PDO::FETCH_ASSOC);

        if ($existing) {
            $upd = $db->prepare('
                UPDATE trip_rider_locations
                SET latitude = :lat, longitude = :lng, speed = :speed, bearing = :bearing, accuracy = :accuracy,
                    is_sharing = :is_sharing, is_online = 1, updated_at = NOW()
                WHERE id = :rid
            ');
            $upd->execute([
                'lat' => $lat,
                'lng' => $lng,
                'speed' => $speed,
                'bearing' => $bearing,
                'accuracy' => $accuracy,
                'is_sharing' => $isSharing,
                'rid' => $existing['id']
            ]);
        } else {
            $ins = $db->prepare('
                INSERT INTO trip_rider_locations (team_id, trip_id, user_id, latitude, longitude, speed, bearing, accuracy, is_sharing, is_online, updated_at)
                VALUES (:team_id, 0, :user_id, :lat, :lng, :speed, :bearing, :accuracy, :is_sharing, 1, NOW())
            ');
            $ins->execute([
                'team_id' => $id,
                'user_id' => $userId,
                'lat' => $lat,
                'lng' => $lng,
                'speed' => $speed,
                'bearing' => $bearing,
                'accuracy' => $accuracy,
                'is_sharing' => $isSharing
            ]);
        }

        Response::success(null, 'Live location updated successfully');
    }

    /**
     * GET /api/teams/{id}/locations
     * Get live locations of all team members actively sharing location.
     */
    public function getLiveLocations(int $id): void {
        $user = AuthMiddleware::authenticate(true);
        $currentUserId = (int)($user['id'] ?? 1);

        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT id, name, destination, starting_point, meeting_point, meeting_point_lat, meeting_point_lng FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
            return;
        }

        $riderStmt = $db->prepare("
            SELECT 
                l.user_id,
                u.full_name AS user_name,
                COALESCE(u.avatar_url, 'ic_avatar_1') AS user_avatar,
                CAST(l.latitude AS DOUBLE) AS latitude,
                CAST(l.longitude AS DOUBLE) AS longitude,
                CAST(l.speed AS FLOAT) AS speed,
                CAST(l.bearing AS FLOAT) AS bearing,
                CAST(l.accuracy AS FLOAT) AS accuracy,
                CAST(l.is_sharing AS UNSIGNED) = 1 AS is_sharing,
                (TIMESTAMPDIFF(SECOND, l.updated_at, NOW()) < 90 AND l.is_online = 1) AS is_online,
                l.updated_at,
                TIMESTAMPDIFF(SECOND, l.updated_at, NOW()) AS updated_seconds_ago
            FROM trip_rider_locations l
            JOIN users u ON l.user_id = u.id
            WHERE l.team_id = :team_id AND l.user_id != :current_user_id AND l.is_sharing = 1
        ");
        $riderStmt->execute([
            'team_id' => $id,
            'current_user_id' => $currentUserId
        ]);
        $riders = $riderStmt->fetchAll(PDO::FETCH_ASSOC);

        $formattedRiders = array_map(function($r) {
            return [
                'user_id' => (int)$r['user_id'],
                'user_name' => (string)$r['user_name'],
                'user_avatar' => (string)$r['user_avatar'],
                'latitude' => (float)$r['latitude'],
                'longitude' => (float)$r['longitude'],
                'speed' => (float)$r['speed'],
                'bearing' => (float)$r['bearing'],
                'accuracy' => (float)$r['accuracy'],
                'is_sharing' => (bool)$r['is_sharing'],
                'is_online' => (bool)$r['is_online'],
                'updated_at' => (string)$r['updated_at'],
                'updated_seconds_ago' => max(0, (int)$r['updated_seconds_ago'])
            ];
        }, $riders);

        Response::success([
            'team_id' => (int)$team['id'],
            'team_name' => (string)$team['name'],
            'destination' => (string)$team['destination'],
            'starting_point' => (string)$team['starting_point'],
            'meeting_point' => (string)($team['meeting_point'] ?? ''),
            'meeting_point_lat' => $team['meeting_point_lat'] !== null ? (float)$team['meeting_point_lat'] : null,
            'meeting_point_lng' => $team['meeting_point_lng'] !== null ? (float)$team['meeting_point_lng'] : null,
            'riders' => $formattedRiders
        ], 'Live locations retrieved');
    }

    /**
     * POST /api/teams/{id}/location-sharing/stop
     */
    public function stopLocationSharing(int $id): void {
        $user = AuthMiddleware::authenticate(true);
        $userId = (int)($user['id'] ?? 1);

        $db = Database::getConnection();
        $stmt = $db->prepare('UPDATE trip_rider_locations SET is_sharing = 0, is_online = 0, updated_at = NOW() WHERE team_id = :team_id AND user_id = :user_id');
        $stmt->execute(['team_id' => $id, 'user_id' => $userId]);

        Response::success(null, 'Location sharing stopped');
    }

    /**
     * POST /api/teams/{id}/leave
     */
    public function leave(int $id): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT id, leader_id, target FROM teams WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $id]);
        $team = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$team) {
            Response::error('Team not found', 404);
        }

        if ((int)$team['leader_id'] === $userId) {
            Response::error('Team owner cannot leave the team.', 400);
        }

        try {
            $db->beginTransaction();

            $del = $db->prepare('DELETE FROM team_members WHERE team_id = :team_id AND user_id = :user_id');
            $del->execute(['team_id' => $id, 'user_id' => $userId]);

            $stopLoc = $db->prepare('UPDATE trip_rider_locations SET is_sharing = 0, is_online = 0 WHERE trip_id = :trip_id AND user_id = :user_id');
            $stopLoc->execute(['trip_id' => $id, 'user_id' => $userId]);

            $updReq = $db->prepare('UPDATE rider_connection_requests SET status = "cancelled" WHERE team_id = :team_id AND (sender_id = :u1 OR receiver_id = :u2) AND status = "accepted"');
            $updReq->execute(['team_id' => $id, 'u1' => $userId, 'u2' => $userId]);

            $cntStmt = $db->prepare('SELECT COUNT(DISTINCT user_id) FROM team_members WHERE team_id = :team_id AND status = "approved"');
            $cntStmt->execute(['team_id' => $id]);
            $remaining = (int)$cntStmt->fetchColumn();

            $newStatus = ($remaining < (int)$team['target']) ? 'open' : 'full';
            $updTeam = $db->prepare('UPDATE teams SET members = :members, status = :status WHERE id = :id');
            $updTeam->execute(['members' => $remaining, 'status' => $newStatus, 'id' => $id]);

            $db->commit();

            Response::success([
                'team_id' => $id,
                'left' => true,
                'remaining_members' => $remaining
            ], 'You have left the team');
        } catch (\Throwable $e) {
            $db->rollBack();
            error_log('TeamController::leave error: ' . $e->getMessage());
            Response::error('Failed to leave team: ' . $e->getMessage(), 500);
        }
    }
}

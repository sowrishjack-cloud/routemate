<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class RideRequestController {
    /**
     * POST /api/rider-requests
     * Send a ride request from authenticated user to another rider.
     */
    public function create(): void {
        $user = AuthMiddleware::authenticate(false);
        $senderId = (int)$user['id'];

        $input = json_decode(file_get_contents('php://input'), true) ?? $_POST;

        $receiverId = (int)($input['receiver_id'] ?? 0);
        $tripId = !empty($input['trip_id']) ? (int)$input['trip_id'] : null;
        $teamId = !empty($input['team_id']) ? (int)$input['team_id'] : null;
        $startLocation = trim((string)($input['start_location'] ?? ''));
        $destination = trim((string)($input['destination'] ?? ''));
        $travelDate = trim((string)($input['travel_date'] ?? ''));
        $proposedBudget = (int)($input['proposed_budget'] ?? 0);
        $message = trim((string)($input['message'] ?? ''));

        $db = Database::getConnection();
        \RouteMate\Helpers\ProfileValidator::requireCompletedProfile($db, $senderId);

        // If team_id is supplied, look up the real team to inherit accurate trip details
        $team = null;
        if ($teamId > 0) {
            $tCheck = $db->prepare('SELECT * FROM teams WHERE id = :tid LIMIT 1');
            $tCheck->execute(['tid' => $teamId]);
            $team = $tCheck->fetch(PDO::FETCH_ASSOC);
            if ($team) {
                if (empty($destination)) $destination = $team['destination'];
                if (empty($startLocation)) $startLocation = $team['start_location'] ?? $team['starting_point'] ?? 'Chennai';
                if (empty($travelDate)) $travelDate = $team['dates'] ?? $team['start_date'] ?? 'Upcoming Weekend';
                if ($proposedBudget <= 0) $proposedBudget = (int)($team['budget'] ?? 2500);
            } else {
                $teamId = null;
            }
        }

        if ($receiverId <= 0) {
            Response::error('Receiver rider ID is required', 422);
        }

        if ($senderId === $receiverId) {
            Response::error('You cannot send a ride request to yourself', 422);
        }

        // If destination or travel date still missing, inherit from receiver's open trip/profile
        if (empty($destination) || empty($travelDate)) {
            $rTrip = $db->prepare('SELECT destination, dates, starting_point, budget FROM trips WHERE creator_id = :uid AND status = "open" LIMIT 1');
            $rTrip->execute(['uid' => $receiverId]);
            $tripData = $rTrip->fetch(PDO::FETCH_ASSOC);
            if ($tripData) {
                if (empty($destination)) $destination = $tripData['destination'];
                if (empty($travelDate)) $travelDate = $tripData['dates'];
                if (empty($startLocation)) $startLocation = $tripData['starting_point'];
                if ($proposedBudget <= 0) $proposedBudget = (int)$tripData['budget'];
            }
        }

        $geocoding = new \RouteMate\Services\GeocodingService();
        if (empty($startLocation)) {
            $startLocation = \RouteMate\Services\GeocodingService::UNAVAILABLE_START_FALLBACK;
        } else {
            $startLocation = $geocoding->sanitizePlaceLabel($startLocation, \RouteMate\Services\GeocodingService::UNAVAILABLE_START_FALLBACK);
        }
        if (empty($destination)) {
            $destination = \RouteMate\Services\GeocodingService::UNAVAILABLE_DEST_FALLBACK;
        } else {
            $destination = $geocoding->sanitizePlaceLabel($destination, \RouteMate\Services\GeocodingService::UNAVAILABLE_DEST_FALLBACK);
        }
        if (empty($travelDate)) $travelDate = 'Upcoming Weekend';

        // 1. Verify receiver exists
        $userCheck = $db->prepare('SELECT id, full_name, avatar_url FROM users WHERE id = :uid LIMIT 1');
        $userCheck->execute(['uid' => $receiverId]);
        $receiver = $userCheck->fetch(PDO::FETCH_ASSOC);

        if (!$receiver) {
            Response::error('Target rider does not exist', 404);
        }
        if (!\RouteMate\Helpers\ProfileValidator::isUserProfileCompleted($db, $receiverId)) {
            Response::error('This rider has not completed their rider profile yet.', 422);
        }

        // 2. Check if there is already a pending request between sender and receiver in either direction
        $dupCheck = $db->prepare('
            SELECT id, sender_id, status FROM rider_connection_requests
            WHERE ((sender_id = :s1 AND receiver_id = :r1) OR (sender_id = :r2 AND receiver_id = :s2))
              AND status = "pending"
            LIMIT 1
        ');
        $dupCheck->execute([
            's1' => $senderId,
            'r1' => $receiverId,
            'r2' => $receiverId,
            's2' => $senderId
        ]);
        if ($dupRow = $dupCheck->fetch(PDO::FETCH_ASSOC)) {
            $msg = ((int)$dupRow['sender_id'] === $receiverId)
                ? 'This rider has already sent you a pending ride request. Check Incoming Requests to accept it.'
                : 'You already have a pending ride request with this rider. Please wait for their response.';
            Response::error($msg, 409);
        }

        // 2b. If targeting a specific team, enforce membership and capacity limits
        if ($team) {
            if ((int)$team['leader_id'] === $senderId) {
                Response::error('You are already the leader of this team.', 409);
            }
            $tmMemberChk = $db->prepare('
                SELECT id FROM team_members
                WHERE team_id = :tid AND user_id = :uid AND status = "approved"
                LIMIT 1
            ');
            $tmMemberChk->execute(['tid' => $teamId, 'uid' => $senderId]);
            if ($tmMemberChk->fetch()) {
                Response::error('You are already an approved member of this team.', 409);
            }
            $capStmt = $db->prepare('
                SELECT COUNT(DISTINCT user_id) FROM team_members
                WHERE team_id = :tid AND status = "approved"
            ');
            $capStmt->execute(['tid' => $teamId]);
            $approvedCount = max((int)($team['members'] ?? 1), (int)$capStmt->fetchColumn());
            $targetCap = max(1, (int)($team['target'] ?? 5));
            if ($approvedCount >= $targetCap || ($team['status'] ?? '') === 'full') {
                Response::error('This team has reached maximum member capacity. No open seats left.', 400);
            }
        }

        // 3. Check if already connected
        $connCheck = $db->prepare('
            SELECT id FROM rider_connection_requests
            WHERE ((sender_id = :s1 AND receiver_id = :r1) OR (sender_id = :r2 AND receiver_id = :s2))
              AND status = "accepted"
            LIMIT 1
        ');
        $connCheck->execute([
            's1' => $senderId,
            'r1' => $receiverId,
            'r2' => $senderId,
            's2' => $receiverId
        ]);
        if ($connCheck->fetch()) {
            Response::error('You are already connected with this rider as riding partners!', 409);
        }

        try {
            $db->beginTransaction();

            // 4. Insert request
            $stmt = $db->prepare('
                INSERT INTO rider_connection_requests (
                    sender_id, receiver_id, trip_id, team_id, start_location, destination,
                    travel_date, proposed_budget, message, status, meeting_point, meeting_point_lat, meeting_point_lng
                ) VALUES (
                    :sender_id, :receiver_id, :trip_id, :team_id, :start_location, :destination,
                    :travel_date, :proposed_budget, :message, "pending", :meeting_point, :meeting_point_lat, :meeting_point_lng
                )
            ');
            $stmt->execute([
                'sender_id' => $senderId,
                'receiver_id' => $receiverId,
                'trip_id' => $tripId,
                'team_id' => $teamId,
                'start_location' => $startLocation,
                'destination' => $destination,
                'travel_date' => $travelDate,
                'proposed_budget' => $proposedBudget,
                'message' => $message !== '' ? $message : null,
                'meeting_point' => $team['meeting_point'] ?? null,
                'meeting_point_lat' => $team['meeting_point_lat'] ?? null,
                'meeting_point_lng' => $team['meeting_point_lng'] ?? null
            ]);
            $requestId = (int)$db->lastInsertId();

            // 5. Create notification for receiver
            $senderName = $user['full_name'] ?? 'A rider';
            $notifMsg = "{$senderName} sent you a ride request for {$destination} ({$travelDate}). Tap to accept or decline.";
            $notifStmt = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:user_id, "New Ride Request!", :msg, "trip_invite")
            ');
            $notifStmt->execute([
                'user_id' => $receiverId,
                'msg' => $notifMsg
            ]);

            $db->commit();

            error_log("RouteMate: Ride request #{$requestId} sent from User #{$senderId} to User #{$receiverId}");

            Response::success([
                'id' => $requestId,
                'sender_id' => $senderId,
                'receiver_id' => $receiverId,
                'destination' => $destination,
                'status' => 'pending'
            ], "Ride request sent to {$receiver['full_name']}!");

        } catch (\Throwable $e) {
            $db->rollBack();
            Response::error('Failed to send ride request: ' . $e->getMessage(), 500);
        }
    }

    /**
     * GET /api/rider-requests/received
     */
    public function getReceived(): void {
        $user = AuthMiddleware::authenticate(false);
        $receiverId = (int)$user['id'];

        $db = Database::getConnection();

        $status = trim((string)($_GET['status'] ?? ''));

        $sql = '
            SELECT r.id, r.sender_id, r.receiver_id, r.trip_id, r.team_id, r.start_location, r.destination,
                   r.travel_date, r.proposed_budget, r.message, r.status, r.created_at, r.updated_at, r.responded_at,
                   u.full_name AS sender_name, u.avatar_url AS sender_avatar, u.is_verified AS sender_is_verified,
                   u.city_state AS sender_city, u.bio AS sender_bio,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience, p.riding_styles, p.helmet_gear_confirmed,
                   COALESCE(rev.avg_rating, 5.0) AS sender_rating,
                   COALESCE(rev.review_count, 0) AS sender_review_count
            FROM rider_connection_requests r
            JOIN users u ON r.sender_id = u.id
            LEFT JOIN rider_profiles p ON r.sender_id = p.user_id
            LEFT JOIN (
                SELECT reviewed_user_id, ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS review_count
                FROM rider_reviews
                WHERE is_reported = 0
                GROUP BY reviewed_user_id
            ) rev ON r.sender_id = rev.reviewed_user_id
            WHERE r.receiver_id = :uid
        ';

        $params = ['uid' => $receiverId];

        if ($status !== '' && in_array(strtolower($status), ['pending', 'accepted', 'rejected', 'cancelled'], true)) {
            $sql .= ' AND r.status = :status';
            $params['status'] = strtolower($status);
        }

        $sql .= ' ORDER BY CASE WHEN r.status = "pending" THEN 0 ELSE 1 END, r.created_at DESC';

        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $geocoding = new \RouteMate\Services\GeocodingService();
        $formatted = array_map(function($r) use ($geocoding) {
            $routeParts = $geocoding->formatRouteDisplay($r['start_location'] ?? '', $r['destination'] ?? '');
            return [
                'id' => (int)$r['id'],
                'sender_id' => (int)$r['sender_id'],
                'receiver_id' => (int)$r['receiver_id'],
                'trip_id' => !empty($r['trip_id']) ? (int)$r['trip_id'] : null,
                'team_id' => !empty($r['team_id']) ? (int)$r['team_id'] : null,
                'start_location' => $routeParts['startingPoint'],
                'destination' => $routeParts['destination'],
                'travel_date' => $r['travel_date'],
                'proposed_budget' => (int)$r['proposed_budget'],
                'message' => $r['message'] ?? '',
                'status' => $r['status'],
                'created_at' => $r['created_at'],
                'responded_at' => $r['responded_at'],
                'time_ago' => self::formatTimeAgo($r['created_at']),
                'sender' => [
                    'id' => (int)$r['sender_id'],
                    'name' => $r['sender_name'],
                    'avatar_url' => $r['sender_avatar'] ?? 'ic_avatar_1',
                    'is_verified' => (bool)$r['sender_is_verified'],
                    'city' => !empty($r['sender_city']) ? $geocoding->sanitizePlaceLabel((string)$r['sender_city'], '') : '',
                    'bio' => $r['sender_bio'] ?? '',
                    'motorcycle_brand_model' => $r['motorcycle_brand_model'] ?? 'Motorcycle',
                    'motorcycle_cc' => (int)($r['motorcycle_cc'] ?? 350),
                    'riding_experience' => $r['riding_experience'] ?? 'Intermediate',
                    'riding_styles' => $r['riding_styles'] ?? '',
                    'helmet_gear_confirmed' => (bool)($r['helmet_gear_confirmed'] ?? false),
                    'rating' => (float)$r['sender_rating'],
                    'review_count' => (int)$r['sender_review_count']
                ]
            ];
        }, $rows);

        Response::success($formatted, 'Received ride requests retrieved');
    }

    /**
     * GET /api/rider-requests/sent
     */
    public function getSent(): void {
        $user = AuthMiddleware::authenticate(false);
        $senderId = (int)$user['id'];

        $db = Database::getConnection();

        $sql = '
            SELECT r.id, r.sender_id, r.receiver_id, r.trip_id, r.team_id, r.start_location, r.destination,
                   r.travel_date, r.proposed_budget, r.message, r.status, r.created_at, r.updated_at, r.responded_at,
                   u.full_name AS receiver_name, u.avatar_url AS receiver_avatar, u.is_verified AS receiver_is_verified,
                   u.city_state AS receiver_city,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience,
                   COALESCE(rev.avg_rating, 5.0) AS receiver_rating,
                   COALESCE(rev.review_count, 0) AS receiver_review_count
            FROM rider_connection_requests r
            JOIN users u ON r.receiver_id = u.id
            LEFT JOIN rider_profiles p ON r.receiver_id = p.user_id
            LEFT JOIN (
                SELECT reviewed_user_id, ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS review_count
                FROM rider_reviews
                WHERE is_reported = 0
                GROUP BY reviewed_user_id
            ) rev ON r.receiver_id = rev.reviewed_user_id
            WHERE r.sender_id = :uid
            ORDER BY r.created_at DESC
        ';

        $stmt = $db->prepare($sql);
        $stmt->execute(['uid' => $senderId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $geocoding = new \RouteMate\Services\GeocodingService();
        $formatted = array_map(function($r) use ($geocoding) {
            $routeParts = $geocoding->formatRouteDisplay($r['start_location'] ?? '', $r['destination'] ?? '');
            return [
                'id' => (int)$r['id'],
                'sender_id' => (int)$r['sender_id'],
                'receiver_id' => (int)$r['receiver_id'],
                'trip_id' => !empty($r['trip_id']) ? (int)$r['trip_id'] : null,
                'team_id' => !empty($r['team_id']) ? (int)$r['team_id'] : null,
                'start_location' => $routeParts['startingPoint'],
                'destination' => $routeParts['destination'],
                'travel_date' => $r['travel_date'],
                'proposed_budget' => (int)$r['proposed_budget'],
                'message' => $r['message'] ?? '',
                'status' => $r['status'],
                'created_at' => $r['created_at'],
                'responded_at' => $r['responded_at'],
                'time_ago' => self::formatTimeAgo($r['created_at']),
                'receiver' => [
                    'id' => (int)$r['receiver_id'],
                    'name' => $r['receiver_name'],
                    'avatar_url' => $r['receiver_avatar'] ?? 'ic_avatar_1',
                    'is_verified' => (bool)$r['receiver_is_verified'],
                    'city' => !empty($r['receiver_city']) ? $geocoding->sanitizePlaceLabel((string)$r['receiver_city'], '') : '',
                    'motorcycle_brand_model' => $r['motorcycle_brand_model'] ?? 'Motorcycle',
                    'motorcycle_cc' => (int)($r['motorcycle_cc'] ?? 350),
                    'riding_experience' => $r['riding_experience'] ?? 'Intermediate',
                    'rating' => (float)$r['receiver_rating'],
                    'review_count' => (int)$r['receiver_review_count']
                ]
            ];
        }, $rows);

        Response::success($formatted, 'Sent ride requests retrieved');
    }

    /**
     * GET /api/rider-requests/pending-count
     */
    public function getPendingCount(): void {
        $user = AuthMiddleware::authenticate(false);
        $receiverId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT COUNT(*) AS pending_count
            FROM rider_connection_requests
            WHERE receiver_id = :uid AND status = "pending"
        ');
        $stmt->execute(['uid' => $receiverId]);
        $count = (int)$stmt->fetchColumn();

        Response::success([
            'pending_count' => $count
        ], 'Pending incoming ride requests count');
    }

    /**
     * PUT /api/rider-requests/{id}/accept
     * Receiver accepts the ride request, creating mutual membership & partner connection.
     */
    public function accept(int $requestId): void {
        $user = AuthMiddleware::authenticate(false);
        $receiverId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT r.*, u.full_name AS sender_name, ru.full_name AS receiver_name
            FROM rider_connection_requests r
            JOIN users u ON r.sender_id = u.id
            JOIN users ru ON r.receiver_id = ru.id
            WHERE r.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $requestId]);
        $req = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$req) {
            Response::error('Ride request not found', 404);
        }

        if ((int)$req['receiver_id'] !== $receiverId) {
            Response::error('Unauthorized: Only the invited rider can accept this request', 403);
        }

        // Idempotent guard: if already accepted, return success safely
        if (strtolower((string)$req['status']) === 'accepted') {
            $existingTeamId = !empty($req['team_id']) ? (int)$req['team_id'] : (!empty($req['trip_id']) ? (int)$req['trip_id'] : 0);
            Response::success([
                'id' => $requestId,
                'status' => 'accepted',
                'sender_id' => (int)$req['sender_id'],
                'sender_name' => $req['sender_name'],
                'receiver_id' => $receiverId,
                'receiver_name' => $req['receiver_name'],
                'destination' => $req['destination'],
                'team_id' => $existingTeamId,
                'already_accepted' => true
            ], "Ride request already accepted.");
            return;
        }

        try {
            $db->beginTransaction();

            $updateStmt = $db->prepare('
                UPDATE rider_connection_requests
                SET status = "accepted", responded_at = NOW()
                WHERE id = :id
            ');
            $updateStmt->execute(['id' => $requestId]);

            $senderId = (int)$req['sender_id'];
            $teamId = !empty($req['team_id']) ? (int)$req['team_id'] : (!empty($req['trip_id']) ? (int)$req['trip_id'] : 0);

            // If direct rider-to-rider request without a team, create a shared team so multiple riders can join
            if ($teamId <= 0) {
                $geocoding = new \RouteMate\Services\GeocodingService();
                $routeParts = $geocoding->formatRouteDisplay($req['start_location'] ?? '', $req['destination'] ?? '');
                $startLoc = $routeParts['startingPoint'];
                $destLoc = $routeParts['destination'];
                $cleanMeeting = !empty($req['meeting_point'])
                    ? $geocoding->sanitizePlaceLabel((string)$req['meeting_point'], $startLoc)
                    : $startLoc;
                $createTeamStmt = $db->prepare('
                    INSERT INTO teams (
                        leader_id, name, destination, starting_point, route_itinerary, dates,
                        distance, duration, budget, members, target, level_required,
                        description, meeting_point, status
                    ) VALUES (
                        :leader_id, :name, :destination, :starting_point, :route, :dates,
                        "TBD", "TBD", :budget, 2, 6, "All levels",
                        :description, :meeting_point, "open"
                    )
                ');
                $createTeamStmt->execute([
                    'leader_id' => $receiverId,
                    'name' => "{$startLoc} → {$destLoc} Crew",
                    'destination' => $destLoc,
                    'starting_point' => $startLoc,
                    'route' => "{$startLoc} → {$destLoc}",
                    'dates' => !empty($req['travel_date']) ? $req['travel_date'] : 'Upcoming Weekend',
                    'budget' => (int)($req['proposed_budget'] ?? 2500),
                    'description' => "Shared ride for {$startLoc} to {$destLoc}.",
                    'meeting_point' => $cleanMeeting
                ]);
                $teamId = (int)$db->lastInsertId();

                $linkReqStmt = $db->prepare('UPDATE rider_connection_requests SET team_id = :tid WHERE id = :id');
                $linkReqStmt->execute(['tid' => $teamId, 'id' => $requestId]);
            }

            // Check team capacity before adding new member
            $teamCapStmt = $db->prepare('SELECT target, leader_id FROM teams WHERE id = :tid LIMIT 1');
            $teamCapStmt->execute(['tid' => $teamId]);
            $teamInfo = $teamCapStmt->fetch(PDO::FETCH_ASSOC);

            $curCountStmt = $db->prepare('SELECT COUNT(DISTINCT user_id) FROM team_members WHERE team_id = :tid AND status = "approved"');
            $curCountStmt->execute(['tid' => $teamId]);
            $curApproved = (int)$curCountStmt->fetchColumn();

            $alreadyMemberStmt = $db->prepare('SELECT id FROM team_members WHERE team_id = :tid AND user_id = :uid AND status = "approved" LIMIT 1');
            $alreadyMemberStmt->execute(['tid' => $teamId, 'uid' => $senderId]);
            $isAlreadyMember = (bool)$alreadyMemberStmt->fetchColumn();

            if ($teamInfo && !$isAlreadyMember && $curApproved >= (int)$teamInfo['target']) {
                $db->rollBack();
                Response::error('Team has reached maximum rider capacity (' . $teamInfo['target'] . ').', 409);
            }

            // Ensure team owner/receiver is in team_members WITHOUT overwriting leader role
            $leaderRole = ($teamInfo && (int)$teamInfo['leader_id'] === $receiverId) ? 'leader' : 'member';
            $ownerInsert = $db->prepare('
                INSERT IGNORE INTO team_members (team_id, user_id, role, status, created_at)
                VALUES (:team_id, :user_id, :role, "approved", NOW())
            ');
            $ownerInsert->execute(['team_id' => $teamId, 'user_id' => $receiverId, 'role' => $leaderRole]);

            // Add sender as approved member (prevent duplicates via unique key)
            $memberInsert = $db->prepare('
                INSERT INTO team_members (team_id, user_id, role, status, created_at)
                VALUES (:team_id, :user_id, "member", "approved", NOW())
                ON DUPLICATE KEY UPDATE status = "approved"
            ');
            $memberInsert->execute(['team_id' => $teamId, 'user_id' => $senderId]);

            // Sync team_join_requests
            $tjUpdate = $db->prepare('
                UPDATE team_join_requests
                SET status = "approved"
                WHERE team_id = :team_id AND user_id IN (:u1, :u2)
            ');
            $tjUpdate->execute(['team_id' => $teamId, 'u1' => $senderId, 'u2' => $receiverId]);

            // Update team members count and status (open/full)
            $countStmt = $db->prepare('
                SELECT COUNT(DISTINCT user_id) FROM team_members
                WHERE team_id = :team_id AND status = "approved"
            ');
            $countStmt->execute(['team_id' => $teamId]);
            $approvedCount = (int)$countStmt->fetchColumn();

            $newTeamStatus = ($teamInfo && $approvedCount >= (int)$teamInfo['target']) ? 'full' : 'open';
            $teamUpd = $db->prepare('UPDATE teams SET members = :members, status = :status WHERE id = :team_id');
            $teamUpd->execute(['members' => $approvedCount, 'status' => $newTeamStatus, 'team_id' => $teamId]);

            // Notify sender that Rider B accepted
            $notifMsg = "{$req['receiver_name']} accepted your ride request for {$req['destination']}! You are now connected riding partners.";
            $notifStmt = $db->prepare('
                INSERT INTO notifications (user_id, title, message, type)
                VALUES (:user_id, "Ride Request Accepted!", :msg, "trip_invite")
            ');
            $notifStmt->execute([
                'user_id' => $senderId,
                'msg' => $notifMsg
            ]);

            $db->commit();

            error_log("RouteMate: Accept request #{$requestId} complete. Users #{$senderId} & #{$receiverId} connected in Team #{$teamId}. Approved members = {$approvedCount}");

            Response::success([
                'id' => $requestId,
                'status' => 'accepted',
                'sender_id' => $senderId,
                'sender_name' => $req['sender_name'],
                'receiver_id' => $receiverId,
                'receiver_name' => $req['receiver_name'],
                'destination' => $req['destination'],
                'team_id' => $teamId,
                'approved_members' => $approvedCount,
                'responded_at' => date('c')
            ], "Ride request accepted! You and {$req['sender_name']} are now riding partners.");

        } catch (\Throwable $e) {
            $db->rollBack();
            Response::error('Failed to accept ride request: ' . $e->getMessage(), 500);
        }
    }

    /**
     * PUT /api/rider-requests/{id}/reject
     */
    public function reject(int $requestId): void {
        $user = AuthMiddleware::authenticate(false);
        $receiverId = (int)$user['id'];

        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT r.*, u.full_name AS sender_name, ru.full_name AS receiver_name
            FROM rider_connection_requests r
            JOIN users u ON r.sender_id = u.id
            JOIN users ru ON r.receiver_id = ru.id
            WHERE r.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $requestId]);
        $req = $stmt->fetch(PDO::FETCH_ASSOC);

        if (!$req) {
            Response::error('Ride request not found', 404);
        }

        if ((int)$req['receiver_id'] !== $receiverId) {
            Response::error('Unauthorized: Only the invited rider can decline this request', 403);
        }

        try {
            $db->beginTransaction();

            $updateStmt = $db->prepare('
                UPDATE rider_connection_requests
                SET status = "rejected", responded_at = NOW()
                WHERE id = :id
            ');
            $updateStmt->execute(['id' => $requestId]);

            $db->commit();

            Response::success([
                'id' => $requestId,
                'status' => 'rejected'
            ], 'Ride request declined.');

        } catch (\Throwable $e) {
            $db->rollBack();
            Response::error('Failed to decline ride request: ' . $e->getMessage(), 500);
        }
    }

    /**
     * GET /api/rider-requests/connections
     */
    public function getConnections(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];

        $db = Database::getConnection();

        // 1. Direct accepted requests
        $sql = '
            SELECT r.id AS connection_id, r.sender_id, r.receiver_id, r.trip_id, r.team_id,
                   r.start_location AS req_start_location, r.destination AS req_destination,
                   r.travel_date AS req_travel_date, r.proposed_budget AS req_budget,
                   r.meeting_point AS req_meeting_point, r.meeting_point_lat AS req_meeting_lat, r.meeting_point_lng AS req_meeting_lng,
                   r.created_at, r.responded_at,
                   CASE WHEN r.sender_id = :uid1 THEN r.receiver_id ELSE r.sender_id END AS partner_id,
                   u.full_name AS partner_name, u.avatar_url AS partner_avatar, u.is_verified AS partner_is_verified,
                   u.city_state AS partner_city, u.phone_number AS partner_phone, u.email AS partner_email, u.bio AS partner_bio,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience, p.riding_styles,
                   COALESCE(rev.avg_rating, 5.0) AS partner_rating,
                   COALESCE(rev.review_count, 0) AS partner_review_count,
                   t.id AS team_rec_id, t.name AS team_name, t.destination AS team_destination,
                   t.starting_point AS team_starting_point, t.dates AS team_dates, t.budget AS team_budget,
                   t.distance AS team_distance, t.duration AS team_duration, t.meeting_point AS team_meeting_point,
                   t.meeting_point_lat AS team_meeting_lat, t.meeting_point_lng AS team_meeting_lng,
                   t.members AS team_members_count, t.leader_id AS team_leader_id
            FROM rider_connection_requests r
            JOIN users u ON (CASE WHEN r.sender_id = :uid2 THEN r.receiver_id ELSE r.sender_id END) = u.id
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            LEFT JOIN (
                SELECT reviewed_user_id, ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS review_count
                FROM rider_reviews
                WHERE is_reported = 0
                GROUP BY reviewed_user_id
            ) rev ON u.id = rev.reviewed_user_id
            LEFT JOIN teams t ON r.team_id = t.id
            WHERE (r.sender_id = :uid3 OR r.receiver_id = :uid4)
              AND r.status = "accepted"
            ORDER BY r.responded_at DESC
        ';

        $stmt = $db->prepare($sql);
        $stmt->execute([
            'uid1' => $userId,
            'uid2' => $userId,
            'uid3' => $userId,
            'uid4' => $userId
        ]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        // 2. Team co-memberships from team_members
        $teamSql = '
            SELECT (100000 + tm2.id) AS connection_id,
                   tm1.user_id AS current_user_id,
                   tm2.user_id AS partner_id,
                   tm2.created_at AS joined_at,
                   u.full_name AS partner_name, u.avatar_url AS partner_avatar, u.is_verified AS partner_is_verified,
                   u.city_state AS partner_city, u.phone_number AS partner_phone, u.email AS partner_email, u.bio AS partner_bio,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience, p.riding_styles,
                   COALESCE(rev.avg_rating, 5.0) AS partner_rating,
                   COALESCE(rev.review_count, 0) AS partner_review_count,
                   t.id AS team_rec_id, t.name AS team_name, t.destination AS team_destination,
                   t.starting_point AS team_starting_point, t.dates AS team_dates, t.budget AS team_budget,
                   t.distance AS team_distance, t.duration AS team_duration, t.meeting_point AS team_meeting_point,
                   t.meeting_point_lat AS team_meeting_lat, t.meeting_point_lng AS team_meeting_lng,
                   t.members AS team_members_count, t.leader_id AS team_leader_id
            FROM team_members tm1
            JOIN team_members tm2 ON tm1.team_id = tm2.team_id AND tm2.user_id != tm1.user_id AND tm2.status = "approved"
            JOIN users u ON tm2.user_id = u.id
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            LEFT JOIN (
                SELECT reviewed_user_id, ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS review_count
                FROM rider_reviews
                WHERE is_reported = 0
                GROUP BY reviewed_user_id
            ) rev ON u.id = rev.reviewed_user_id
            JOIN teams t ON tm1.team_id = t.id
            WHERE tm1.user_id = :uid_tm AND tm1.status = "approved"
            ORDER BY tm2.created_at DESC
        ';

        $teamStmt = $db->prepare($teamSql);
        $teamStmt->execute(['uid_tm' => $userId]);
        $teamRows = $teamStmt->fetchAll(PDO::FETCH_ASSOC);

        $mergedPartners = [];
        $seenTeamPartnerKeys = [];

        $geocoding = new \RouteMate\Services\GeocodingService();

        foreach (array_merge($teamRows, $rows) as $r) {
            $pId = (int)$r['partner_id'];
            $tId = !empty($r['team_rec_id']) ? (int)$r['team_rec_id'] : (!empty($r['team_id']) ? (int)$r['team_id'] : 0);
            $dedupKey = "{$tId}_{$pId}";
            if (in_array($dedupKey, $seenTeamPartnerKeys, true)) continue;
            $seenTeamPartnerKeys[] = $dedupKey;

            $rawDest = !empty($r['team_destination']) ? $r['team_destination'] : ($r['req_destination'] ?? '');
            $rawStart = !empty($r['team_starting_point']) ? $r['team_starting_point'] : ($r['req_start_location'] ?? '');
            $routeParts = $geocoding->formatRouteDisplay($rawStart, $rawDest);
            $dest = $routeParts['destination'];
            $start = $routeParts['startingPoint'];
            $rawMp = !empty($r['team_meeting_point']) ? $r['team_meeting_point'] : ($r['req_meeting_point'] ?? '');
            $mpLat = !empty($r['team_meeting_lat']) ? (float)$r['team_meeting_lat'] : (!empty($r['req_meeting_lat']) ? (float)$r['req_meeting_lat'] : null);
            $mpLng = !empty($r['team_meeting_lng']) ? (float)$r['team_meeting_lng'] : (!empty($r['req_meeting_lng']) ? (float)$r['req_meeting_lng'] : null);
            if ($rawMp !== '' && !$geocoding->isRawCoordinateOrId($rawMp)) {
                $mp = $rawMp;
            } elseif ($mpLat !== null && $mpLng !== null) {
                $mp = $geocoding->reverseGeocode($mpLat, $mpLng) ?: 'Meeting point set on map';
            } elseif ($rawMp !== '') {
                $mp = $geocoding->sanitizePlaceLabel($rawMp, 'Meeting point pending');
            } else {
                $mp = 'Not set yet';
            }

            $teamId = !empty($r['team_rec_id']) ? (int)$r['team_rec_id'] : (!empty($r['team_id']) ? (int)$r['team_id'] : null);
            $teamName = !empty($r['team_name']) ? (string)$r['team_name'] : 'Direct Ride Partner';
            $budget = !empty($r['team_budget']) ? (int)$r['team_budget'] : (!empty($r['req_budget']) ? (int)$r['req_budget'] : 0);
            $travelDate = !empty($r['team_dates']) ? (string)$r['team_dates'] : (!empty($r['req_travel_date']) ? (string)$r['req_travel_date'] : 'Upcoming Weekend');
            $distance = !empty($r['team_distance']) ? (string)$r['team_distance'] : '150 km';
            $cleanPartnerCity = !empty($r['partner_city']) ? $geocoding->sanitizePlaceLabel((string)$r['partner_city'], '') : '';

            $mergedPartners[] = [
                'connection_id' => (int)$r['connection_id'],
                'partner_id' => $pId,
                'partner_name' => (string)$r['partner_name'],
                'partner_avatar' => !empty($r['partner_avatar']) ? (string)$r['partner_avatar'] : 'ic_avatar_1',
                'partner_is_verified' => (bool)($r['partner_is_verified'] ?? false),
                'partner_city' => $cleanPartnerCity,
                'partner_phone' => !empty($r['partner_phone']) ? (string)$r['partner_phone'] : '',
                'partner_email' => !empty($r['partner_email']) ? (string)$r['partner_email'] : '',
                'partner_bio' => !empty($r['partner_bio']) ? (string)$r['partner_bio'] : '',
                'motorcycle_brand_model' => !empty($r['motorcycle_brand_model']) ? (string)$r['motorcycle_brand_model'] : 'Motorcycle',
                'motorcycle_cc' => (int)($r['motorcycle_cc'] ?? 350),
                'riding_experience' => !empty($r['riding_experience']) ? (string)$r['riding_experience'] : 'Intermediate',
                'riding_styles' => !empty($r['riding_styles']) ? (string)$r['riding_styles'] : '',
                'rating' => (float)($r['partner_rating'] ?? 5.0),
                'review_count' => (int)($r['partner_review_count'] ?? 0),
                'route' => $routeParts['route'],
                'start_location' => $start,
                'destination' => $dest,
                'travel_date' => $travelDate,
                'budget' => $budget,
                'connected_since' => !empty($r['responded_at']) ? $r['responded_at'] : (!empty($r['joined_at']) ? $r['joined_at'] : date('c')),
                'team_id' => $teamId,
                'trip_id' => !empty($r['trip_id']) ? (int)$r['trip_id'] : null,
                'team_name' => $teamName,
                'meeting_point' => $mp,
                'meeting_point_lat' => $mpLat,
                'meeting_point_lng' => $mpLng,
                'distance' => $distance,
                'members_count' => (int)($r['team_members_count'] ?? 2),
                'riding_status' => 'Accepted',
                'is_team_owner' => ((int)($r['team_leader_id'] ?? 0) === $userId)
            ];
        }

        error_log("RouteMate: getConnections for User #{$userId} returned " . count($mergedPartners) . " connected partners");

        Response::success($mergedPartners, 'Accepted rider connections retrieved');
    }

    /**
     * GET /api/rider-requests/{id}
     */
    public function getDetails(int $requestId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        $stmt = $db->prepare('
            SELECT r.*, su.full_name AS sender_name, su.avatar_url AS sender_avatar,
                   ru.full_name AS receiver_name, ru.avatar_url AS receiver_avatar
            FROM rider_connection_requests r
            JOIN users su ON r.sender_id = su.id
            JOIN users ru ON r.receiver_id = ru.id
            WHERE r.id = :id AND (r.sender_id = :u1 OR r.receiver_id = :u2)
            LIMIT 1
        ');
        $stmt->execute(['id' => $requestId, 'u1' => $userId, 'u2' => $userId]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);
        if (!$row) {
            Response::error('Ride request not found', 404);
        }
        Response::success($row, 'Ride request details retrieved');
    }

    /**
     * PUT/POST /api/rider-requests/{id}/cancel
     */
    public function cancel(int $requestId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        $stmt = $db->prepare('SELECT id, sender_id, status FROM rider_connection_requests WHERE id = :id LIMIT 1');
        $stmt->execute(['id' => $requestId]);
        $req = $stmt->fetch(PDO::FETCH_ASSOC);
        if (!$req) {
            Response::error('Ride request not found', 404);
        }
        if ((int)$req['sender_id'] !== $userId) {
            Response::error('Only the sender can cancel this ride request', 403);
        }
        if ($req['status'] !== 'pending') {
            Response::error('Only pending requests can be cancelled', 409);
        }

        $upd = $db->prepare('UPDATE rider_connection_requests SET status = "cancelled" WHERE id = :id');
        $upd->execute(['id' => $requestId]);

        Response::success(['id' => $requestId, 'status' => 'cancelled'], 'Ride request cancelled');
    }

    /**
     * DELETE /api/rider-requests/connections/{id}
     * POST /api/rider-requests/connections/{id}/disconnect
     */
    public function disconnect(int $connectionId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        try {
            $db->beginTransaction();
            $teamId = null;
            $partnerId = null;

            if ($connectionId >= 100000) {
                $tmId = $connectionId - 100000;
                $tmStmt = $db->prepare('SELECT team_id, user_id FROM team_members WHERE id = :tmid LIMIT 1');
                $tmStmt->execute(['tmid' => $tmId]);
                $tmRow = $tmStmt->fetch(PDO::FETCH_ASSOC);
                if (!$tmRow) {
                    $db->rollBack();
                    Response::error('Connection not found', 404);
                }
                $teamId = (int)$tmRow['team_id'];
                $partnerId = (int)$tmRow['user_id'];

                // Verify caller is in this team
                $meStmt = $db->prepare('SELECT id FROM team_members WHERE team_id = :tid AND user_id = :uid AND status = "approved" LIMIT 1');
                $meStmt->execute(['tid' => $teamId, 'uid' => $userId]);
                if (!$meStmt->fetch()) {
                    $db->rollBack();
                    Response::error('You are not part of this connection', 403);
                }
            } else {
                $reqStmt = $db->prepare('SELECT id, sender_id, receiver_id, team_id, status FROM rider_connection_requests WHERE id = :id LIMIT 1');
                $reqStmt->execute(['id' => $connectionId]);
                $reqRow = $reqStmt->fetch(PDO::FETCH_ASSOC);
                if (!$reqRow) {
                    $db->rollBack();
                    Response::error('Connection not found', 404);
                }
                $senderId = (int)$reqRow['sender_id'];
                $receiverId = (int)$reqRow['receiver_id'];
                if ($senderId !== $userId && $receiverId !== $userId) {
                    $db->rollBack();
                    Response::error('Unauthorized to disconnect this connection', 403);
                }
                $partnerId = ($senderId === $userId) ? $receiverId : $senderId;
                $teamId = !empty($reqRow['team_id']) ? (int)$reqRow['team_id'] : null;

                $upd = $db->prepare('UPDATE rider_connection_requests SET status = "cancelled" WHERE id = :id');
                $upd->execute(['id' => $connectionId]);
            }

            // Also cancel any accepted direct connection requests between these two users on the same team
            if ($partnerId) {
                $cancelBoth = $db->prepare('
                    UPDATE rider_connection_requests
                    SET status = "cancelled"
                    WHERE ((sender_id = :u1 AND receiver_id = :p1) OR (sender_id = :p2 AND receiver_id = :u2))
                      AND status = "accepted"
                ');
                $cancelBoth->execute(['u1' => $userId, 'p1' => $partnerId, 'p2' => $partnerId, 'u2' => $userId]);
            }

            // If there is an associated team, remove current user from team_members (if not sole leader) or mark left
            if ($teamId) {
                $delMember = $db->prepare('DELETE FROM team_members WHERE team_id = :tid AND user_id = :uid');
                $delMember->execute(['tid' => $teamId, 'uid' => $userId]);

                $cntStmt = $db->prepare('SELECT COUNT(DISTINCT user_id) FROM team_members WHERE team_id = :tid AND status = "approved"');
                $cntStmt->execute(['tid' => $teamId]);
                $remaining = max(0, (int)$cntStmt->fetchColumn());

                $updTeam = $db->prepare('UPDATE teams SET members = :m WHERE id = :tid');
                $updTeam->execute(['m' => $remaining, 'tid' => $teamId]);
            }

            $db->commit();
            Response::success(['connection_id' => $connectionId, 'disconnected' => true], 'Disconnected successfully');
        } catch (\Throwable $e) {
            if ($db->inTransaction()) {
                $db->rollBack();
            }
            Response::serverError('Failed to disconnect partner', $e, 500);
        }
    }

    private function resolveConnectionContext(PDO $db, int $userId, int $connectionId): ?array {
        if ($connectionId >= 100000) {
            $tmId = $connectionId - 100000;
            $stmt = $db->prepare('
                SELECT tm2.user_id AS partner_id, u.full_name AS partner_name, u.city_state AS partner_city,
                       me.city_state AS my_city, t.id AS team_id, t.starting_point, t.destination,
                       t.meeting_point, t.meeting_point_lat, t.meeting_point_lng
                FROM team_members tm2
                JOIN team_members tm1 ON tm1.team_id = tm2.team_id AND tm1.user_id = :uid AND tm1.status = "approved"
                JOIN teams t ON t.id = tm2.team_id
                JOIN users u ON u.id = tm2.user_id
                JOIN users me ON me.id = :uid2
                WHERE tm2.id = :tmid AND tm2.status = "approved"
                LIMIT 1
            ');
            $stmt->execute(['uid' => $userId, 'uid2' => $userId, 'tmid' => $tmId]);
            $row = $stmt->fetch(PDO::FETCH_ASSOC);
            return $row ?: null;
        }

        $stmt = $db->prepare('
            SELECT r.id AS request_id, r.team_id,
                   CASE WHEN r.sender_id = :u1 THEN r.receiver_id ELSE r.sender_id END AS partner_id,
                   u.full_name AS partner_name, u.city_state AS partner_city,
                   me.city_state AS my_city,
                   COALESCE(NULLIF(t.starting_point, ""), r.start_location) AS starting_point,
                   COALESCE(NULLIF(t.destination, ""), r.destination) AS destination,
                   COALESCE(NULLIF(t.meeting_point, ""), r.meeting_point) AS meeting_point,
                   COALESCE(t.meeting_point_lat, r.meeting_point_lat) AS meeting_point_lat,
                   COALESCE(t.meeting_point_lng, r.meeting_point_lng) AS meeting_point_lng
            FROM rider_connection_requests r
            JOIN users u ON u.id = (CASE WHEN r.sender_id = :u2 THEN r.receiver_id ELSE r.sender_id END)
            JOIN users me ON me.id = :u3
            LEFT JOIN teams t ON t.id = r.team_id
            WHERE r.id = :id AND (r.sender_id = :u4 OR r.receiver_id = :u5)
            LIMIT 1
        ');
        $stmt->execute(['u1' => $userId, 'u2' => $userId, 'u3' => $userId, 'id' => $connectionId, 'u4' => $userId, 'u5' => $userId]);
        $row = $stmt->fetch(PDO::FETCH_ASSOC);
        return $row ?: null;
    }

    /**
     * GET /api/rider-requests/connections/{id}/meeting-point
     */
    public function getMeetingPoint(int $connectionId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        $ctx = $this->resolveConnectionContext($db, $userId, $connectionId);
        if (!$ctx) {
            Response::error('Connection not found or unauthorized', 404);
        }

        $geocoding = new \RouteMate\Services\GeocodingService();
        $routing = new \RouteMate\Services\RoutingService();

        $partnerId = (int)$ctx['partner_id'];
        $teamId = !empty($ctx['team_id']) ? (int)$ctx['team_id'] : null;
        $startName = (string)($ctx['starting_point'] ?? '');
        $destName = (string)($ctx['destination'] ?? '');

        // Fetch live GPS locations from trip_rider_locations
        $locStmt = $db->prepare('
            SELECT user_id, latitude, longitude, speed, bearing, accuracy, is_sharing, updated_at
            FROM trip_rider_locations
            WHERE user_id IN (:u1, :p1)
            ' . ($teamId ? 'AND (trip_id = :tid OR trip_id IS NULL)' : '') . '
            ORDER BY updated_at DESC
        ');
        $locParams = ['u1' => $userId, 'p1' => $partnerId];
        if ($teamId) $locParams['tid'] = $teamId;
        $locStmt->execute($locParams);
        $locRows = $locStmt->fetchAll(PDO::FETCH_ASSOC);

        $myLocation = null;
        $partnerLocation = null;
        foreach ($locRows as $lr) {
            $uid = (int)$lr['user_id'];
            $entry = [
                'user_id' => $uid,
                'latitude' => (float)$lr['latitude'],
                'longitude' => (float)$lr['longitude'],
                'speed' => (float)($lr['speed'] ?? 0),
                'bearing' => (float)($lr['bearing'] ?? 0),
                'accuracy' => (float)($lr['accuracy'] ?? 0),
                'is_sharing' => (bool)$lr['is_sharing'],
                'updated_at' => $lr['updated_at']
            ];
            if ($uid === $userId && $myLocation === null) $myLocation = $entry;
            if ($uid === $partnerId && $partnerLocation === null) $partnerLocation = $entry;
        }

        $destGeo = $destName !== '' ? $geocoding->geocode($destName) : null;
        $startGeo = $startName !== '' ? $geocoding->geocode($startName) : null;
        $partnerCityGeo = !empty($ctx['partner_city']) ? $geocoding->geocode((string)$ctx['partner_city']) : null;
        $myCityGeo = !empty($ctx['my_city']) ? $geocoding->geocode((string)$ctx['my_city']) : null;

        $mpLat = isset($ctx['meeting_point_lat']) && $ctx['meeting_point_lat'] !== null ? (float)$ctx['meeting_point_lat'] : null;
        $mpLng = isset($ctx['meeting_point_lng']) && $ctx['meeting_point_lng'] !== null ? (float)$ctx['meeting_point_lng'] : null;
        $mpLabel = !empty($ctx['meeting_point']) ? (string)$ctx['meeting_point'] : '';
        $recalculate = !empty($_GET['recalculate']);

        // Calculate shared-route meeting point along route towards destination if missing or recalculate=1
        $myOriginLat = $myLocation['latitude'] ?? ($myCityGeo['lat'] ?? ($startGeo['lat'] ?? null));
        $myOriginLon = $myLocation['longitude'] ?? ($myCityGeo['lon'] ?? ($startGeo['lon'] ?? null));
        $partnerOriginLat = $partnerLocation['latitude'] ?? ($partnerCityGeo['lat'] ?? ($startGeo['lat'] ?? null));
        $partnerOriginLon = $partnerLocation['longitude'] ?? ($partnerCityGeo['lon'] ?? ($startGeo['lon'] ?? null));

        if (($mpLat === null || $mpLng === null || $recalculate) && $destGeo && $myOriginLat !== null && $myOriginLon !== null) {
            // Try route from midpoint of both riders toward destination, picking ~35% along shared corridor
            $seedLat = ($partnerOriginLat !== null) ? ($myOriginLat + $partnerOriginLat) / 2.0 : $myOriginLat;
            $seedLon = ($partnerOriginLon !== null) ? ($myOriginLon + $partnerOriginLon) / 2.0 : $myOriginLon;

            $routeToDest = $routing->calculateRoute((float)$seedLat, (float)$seedLon, (float)$destGeo['lat'], (float)$destGeo['lon']);
            if ($routeToDest && !empty($routeToDest['routes'][0]['coordinates'])) {
                $coords = $routeToDest['routes'][0]['coordinates'];
                $idx = min(count($coords) - 1, max(0, (int)floor(count($coords) * 0.35)));
                $mpLng = (float)$coords[$idx][0];
                $mpLat = (float)$coords[$idx][1];
                $mpLabel = $geocoding->reverseGeocode($mpLat, $mpLng) ?: 'Shared Route Meeting Point';
            } else {
                $mpLat = round(((float)$seedLat + (float)$destGeo['lat']) / 2.0, 6);
                $mpLng = round(((float)$seedLon + (float)$destGeo['lon']) / 2.0, 6);
                $mpLabel = $geocoding->reverseGeocode($mpLat, $mpLng) ?: 'Route Midpoint';
            }
        }

        // Compute routes from both riders to the meeting point
        $myRoute = null;
        if ($mpLat !== null && $mpLng !== null && $myOriginLat !== null && $myOriginLon !== null) {
            $r1 = $routing->calculateRoute((float)$myOriginLat, (float)$myOriginLon, $mpLat, $mpLng);
            if ($r1 && !empty($r1['routes'][0])) {
                $myRoute = $r1['routes'][0];
            }
        }

        $partnerRoute = null;
        if ($mpLat !== null && $mpLng !== null && $partnerOriginLat !== null && $partnerOriginLon !== null) {
            $r2 = $routing->calculateRoute((float)$partnerOriginLat, (float)$partnerOriginLon, $mpLat, $mpLng);
            if ($r2 && !empty($r2['routes'][0])) {
                $partnerRoute = $r2['routes'][0];
            }
        }

        Response::success([
            'connection_id' => $connectionId,
            'team_id' => $teamId,
            'partner_id' => $partnerId,
            'partner_name' => $ctx['partner_name'],
            'starting_point' => $startName,
            'destination' => $destName,
            'destination_coords' => $destGeo ? ['lat' => $destGeo['lat'], 'lon' => $destGeo['lon']] : null,
            'meeting_point' => $mpLabel !== '' ? $mpLabel : 'Not set yet',
            'latitude' => $mpLat,
            'longitude' => $mpLng,
            'my_location' => $myLocation ?: ($myOriginLat !== null ? ['latitude' => $myOriginLat, 'longitude' => $myOriginLon, 'is_fallback_city' => true] : null),
            'partner_location' => $partnerLocation ?: ($partnerOriginLat !== null ? ['latitude' => $partnerOriginLat, 'longitude' => $partnerOriginLon, 'is_fallback_city' => true] : null),
            'my_route_to_meeting_point' => $myRoute,
            'partner_route_to_meeting_point' => $partnerRoute
        ], 'Meeting point and route data retrieved');
    }

    /**
     * PUT/POST /api/rider-requests/connections/{id}/meeting-point
     */
    public function updateMeetingPoint(int $connectionId): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $db = Database::getConnection();

        $ctx = $this->resolveConnectionContext($db, $userId, $connectionId);
        if (!$ctx) {
            Response::error('Connection not found or unauthorized', 404);
        }

        $input = json_decode(file_get_contents('php://input'), true) ?? $_POST;
        $label = trim((string)($input['meeting_point'] ?? ''));
        $lat = isset($input['latitude']) ? (float)$input['latitude'] : null;
        $lng = isset($input['longitude']) ? (float)$input['longitude'] : null;

        if ($label === '' && ($lat === null || $lng === null)) {
            Response::error('Meeting point name or coordinates are required', 422);
        }

        $geocoding = new \RouteMate\Services\GeocodingService();
        if (($lat === null || $lng === null) && $label !== '') {
            $geo = $geocoding->geocode($label);
            if ($geo) {
                $lat = (float)$geo['lat'];
                $lng = (float)$geo['lon'];
            }
        }
        if ($label === '' && $lat !== null && $lng !== null) {
            $label = $geocoding->reverseGeocode($lat, $lng) ?: 'Custom Meeting Point';
        }

        $teamId = !empty($ctx['team_id']) ? (int)$ctx['team_id'] : null;
        $partnerId = (int)$ctx['partner_id'];

        if (!empty($ctx['request_id'])) {
            $updReq = $db->prepare('UPDATE rider_connection_requests SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng WHERE id = :id');
            $updReq->execute(['mp' => $label, 'lat' => $lat, 'lng' => $lng, 'id' => (int)$ctx['request_id']]);
        }

        if ($teamId) {
            $updTeam = $db->prepare('UPDATE teams SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng WHERE id = :tid');
            $updTeam->execute(['mp' => $label, 'lat' => $lat, 'lng' => $lng, 'tid' => $teamId]);

            $updAllReqs = $db->prepare('UPDATE rider_connection_requests SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng WHERE team_id = :tid');
            $updAllReqs->execute(['mp' => $label, 'lat' => $lat, 'lng' => $lng, 'tid' => $teamId]);
        } else {
            $updPair = $db->prepare('
                UPDATE rider_connection_requests
                SET meeting_point = :mp, meeting_point_lat = :lat, meeting_point_lng = :lng
                WHERE ((sender_id = :u1 AND receiver_id = :p1) OR (sender_id = :p2 AND receiver_id = :u2))
                  AND status = "accepted"
            ');
            $updPair->execute(['mp' => $label, 'lat' => $lat, 'lng' => $lng, 'u1' => $userId, 'p1' => $partnerId, 'p2' => $partnerId, 'u2' => $userId]);
        }

        Response::success([
            'connection_id' => $connectionId,
            'team_id' => $teamId,
            'meeting_point' => $label,
            'latitude' => $lat,
            'longitude' => $lng
        ], 'Meeting point updated successfully');
    }

    private static function formatTimeAgo(string $timestamp): String {
        $time = strtotime($timestamp);
        if (!$time) return 'Just now';
        $diff = time() - $time;
        if ($diff < 60) return 'Just now';
        if ($diff < 3600) return floor($diff / 60) . ' mins ago';
        if ($diff < 86400) return floor($diff / 3600) . ' hours ago';
        return floor($diff / 86400) . ' days ago';
    }
}

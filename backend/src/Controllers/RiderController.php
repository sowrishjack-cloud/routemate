<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class RiderController {
    /**
     * GET /api/riders
     * Returns real registered riders available to connect.
     * When authenticated, excludes the calling user so riders see each other, not themselves.
     */
    public function index(): void {
        $db = Database::getConnection();

        // 1. Check if an authenticated user is requesting, so we exclude them from the list
        $currentUser = AuthMiddleware::authenticate(true);
        $currentUserId = $currentUser ? (int)$currentUser['id'] : 0;

        $destination = trim((string)($_GET['destination'] ?? ''));
        $maxBudget = isset($_GET['max_budget']) && is_numeric($_GET['max_budget']) ? (int)$_GET['max_budget'] : null;
        $level = trim((string)($_GET['level'] ?? ''));

        // 2. Query all registered users and their rider profiles, plus any active open trip
        $sql = '
            SELECT u.id AS user_id,
                   u.full_name AS name,
                   u.avatar_url,
                   u.is_verified,
                   u.city_state,
                   u.bio,
                   p.riding_experience,
                   p.years_experience,
                   p.motorcycle_brand_model,
                   p.motorcycle_cc,
                   p.starting_city,
                   p.preferred_destinations,
                   p.typical_distance,
                   p.max_budget,
                   COALESCE(tm.id, t.id) AS trip_id,
                   COALESCE(tm.destination, t.destination) AS trip_destination,
                   COALESCE(tm.dates, t.dates) AS trip_dates,
                   COALESCE(tm.level_required, t.level_required) AS trip_level,
                   COALESCE(tm.budget, t.budget) AS trip_budget,
                   COALESCE(tm.description, t.description) AS trip_description,
                   COALESCE(tm.starting_point, t.starting_point) AS trip_starting_point,
                   COALESCE(tm.distance, t.distance) AS trip_distance,
                   COALESCE(tm.duration, t.duration) AS trip_duration,
                   COALESCE(tm.meeting_point, t.meeting_point) AS trip_meeting_point,
                   COALESCE(CONCAT(tm.members, " / ", tm.target, " riders"), t.rider_count_display, "1 rider") AS trip_rider_count,
                   COALESCE(tm.status, t.status) AS trip_status,
                   tm.id AS active_team_id
            FROM users u
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            LEFT JOIN (
                SELECT id, leader_id, destination, dates, budget, description, starting_point, distance, duration, meeting_point, status, members, target, level_required
                FROM teams
                WHERE status IN ("open", "active")
                ORDER BY id DESC
            ) tm ON tm.leader_id = u.id
            LEFT JOIN (
                SELECT * FROM trips WHERE status = "open" ORDER BY id DESC
            ) t ON t.creator_id = u.id
            WHERE 1=1
        ';

        $params = [];

        // Exclude the currently logged-in user so Rider A does not see themselves, but DOES see Rider B
        if ($currentUserId > 0) {
            $sql .= ' AND u.id != :current_user_id';
            $params['current_user_id'] = $currentUserId;
        }

        if ($destination !== '' && strtolower($destination) !== 'all') {
            $sql .= ' AND (
                t.destination LIKE :destination 
                OR tm.destination LIKE :destination_tm
                OR p.preferred_destinations LIKE :destination2 
                OR p.starting_city LIKE :destination3 
                OR u.city_state LIKE :destination4
            )';
            $params['destination'] = "%{$destination}%";
            $params['destination_tm'] = "%{$destination}%";
            $params['destination2'] = "%{$destination}%";
            $params['destination3'] = "%{$destination}%";
            $params['destination4'] = "%{$destination}%";
        }

        if ($maxBudget !== null && $maxBudget > 0) {
            $sql .= ' AND (
                (tm.budget IS NOT NULL AND tm.budget <= :max_budget_tm)
                OR (t.budget IS NOT NULL AND t.budget <= :max_budget)
                OR (p.max_budget IS NOT NULL AND p.max_budget <= :max_budget2)
                OR (tm.budget IS NULL AND t.budget IS NULL AND p.max_budget IS NULL)
            )';
            $params['max_budget'] = $maxBudget;
            $params['max_budget_tm'] = $maxBudget;
            $params['max_budget2'] = $maxBudget;
        }

        if ($level !== '' && strtolower($level) !== 'any' && strtolower($level) !== 'all levels') {
            $sql .= ' AND (
                p.riding_experience = :level 
                OR tm.level_required = :level_tm
                OR tm.level_required = "All levels"
                OR t.level_required = :level2 
                OR t.level_required = "Any"
                OR p.riding_experience IS NULL
            )';
            $params['level'] = $level;
            $params['level_tm'] = $level;
            $params['level2'] = $level;
        }

        $sql .= ' GROUP BY u.id ORDER BY u.id DESC';

        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $riders = $stmt->fetchAll(PDO::FETCH_ASSOC);

        // Format each registered user with real database user ID
        $formatted = array_map(function($r) {
            $userIdStr = (string)$r['user_id'];
            $dest = !empty($r['trip_destination']) ? (string)$r['trip_destination'] : (!empty($r['preferred_destinations']) ? trim(explode(',', (string)$r['preferred_destinations'])[0]) : 'Scenic Hill Route');
            $dates = !empty($r['trip_dates']) ? (string)$r['trip_dates'] : 'Upcoming Weekend';
            $exp = !empty($r['riding_experience']) ? (string)$r['riding_experience'] : (!empty($r['trip_level']) ? (string)$r['trip_level'] : 'Intermediate');
            $budget = !empty($r['trip_budget']) ? (int)$r['trip_budget'] : (!empty($r['max_budget']) ? (int)$r['max_budget'] : 3000);
            $startPoint = !empty($r['trip_starting_point']) ? (string)$r['trip_starting_point'] : (!empty($r['starting_city']) ? (string)$r['starting_city'] : (!empty($r['city_state']) ? (string)$r['city_state'] : 'Chennai'));
            $desc = !empty($r['trip_description']) ? (string)$r['trip_description'] : (!empty($r['bio']) ? (string)$r['bio'] : (!empty($r['motorcycle_brand_model']) ? "Riding {$r['motorcycle_brand_model']}. Looking for ride partners." : 'Motorcycle road trip enthusiast.'));

            return [
                'id' => $userIdStr, // Real database user ID!
                'name' => !empty($r['name']) ? (string)$r['name'] : 'Rider ' . $userIdStr,
                'destination' => $dest,
                'teamId' => !empty($r['active_team_id']) ? (int)$r['active_team_id'] : null,
                'dates' => $dates,
                'level' => $exp,
                'budget' => $budget,
                'description' => $desc,
                'startingPoint' => $startPoint,
                'distance' => !empty($r['trip_distance']) ? (string)$r['trip_distance'] : (!empty($r['typical_distance']) ? (string)$r['typical_distance'] : '150 km'),
                'duration' => !empty($r['trip_duration']) ? (string)$r['trip_duration'] : 'Weekend (2-3 days)',
                'meetingPoint' => !empty($r['trip_meeting_point']) ? (string)$r['trip_meeting_point'] : ($startPoint . ' Highway Point'),
                'riderCount' => !empty($r['trip_rider_count']) ? (string)$r['trip_rider_count'] : '1 rider',
                'avatarUrl' => !empty($r['avatar_url']) ? (string)$r['avatar_url'] : 'ic_avatar_1',
                'isVerified' => (bool)($r['is_verified'] ?? false),
                'status' => 'open'
            ];
        }, $riders);

        Response::success($formatted, 'Available registered riders retrieved');
    }

    /**
     * GET /api/riders/{id}
     * Returns details of a specific rider by their real database user ID.
     */
    public function show(int $id): void {
        $db = Database::getConnection();

        // 1. Try finding by user ID
        $stmt = $db->prepare('
            SELECT u.id AS user_id,
                   u.full_name AS name,
                   u.avatar_url,
                   u.is_verified,
                   u.city_state,
                   u.bio,
                   p.riding_experience,
                   p.years_experience,
                   p.motorcycle_brand_model,
                   p.motorcycle_cc,
                   p.starting_city,
                   p.preferred_destinations,
                   p.typical_distance,
                   p.max_budget,
                   COALESCE(tm.id, t.id) AS trip_id,
                   COALESCE(tm.destination, t.destination) AS trip_destination,
                   COALESCE(tm.dates, t.dates) AS trip_dates,
                   COALESCE(tm.level_required, t.level_required) AS trip_level,
                   COALESCE(tm.budget, t.budget) AS trip_budget,
                   COALESCE(tm.description, t.description) AS trip_description,
                   COALESCE(tm.starting_point, t.starting_point) AS trip_starting_point,
                   COALESCE(tm.distance, t.distance) AS trip_distance,
                   COALESCE(tm.duration, t.duration) AS trip_duration,
                   COALESCE(tm.meeting_point, t.meeting_point) AS trip_meeting_point,
                   COALESCE(CONCAT(tm.members, " / ", tm.target, " riders"), t.rider_count_display, "1 rider") AS trip_rider_count,
                   COALESCE(tm.status, t.status) AS trip_status,
                   tm.id AS active_team_id
            FROM users u
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            LEFT JOIN trips t ON t.creator_id = u.id AND t.status = "open"
            LEFT JOIN (
                SELECT id, leader_id, destination, dates, budget, description, starting_point, distance, duration, meeting_point, status, members, target, level_required
                FROM teams
                WHERE status IN ("open", "active")
                ORDER BY id DESC
            ) tm ON tm.leader_id = u.id
            WHERE u.id = :id
            LIMIT 1
        ');
        $stmt->execute(['id' => $id]);
        $r = $stmt->fetch(PDO::FETCH_ASSOC);

        // 2. Fallback to trip ID if user ID did not match (legacy compatibility)
        if (!$r) {
            $tripStmt = $db->prepare('
                SELECT u.id AS user_id,
                       u.full_name AS name,
                       u.avatar_url,
                       u.is_verified,
                       u.city_state,
                       u.bio,
                       p.riding_experience,
                       p.years_experience,
                       p.motorcycle_brand_model,
                       p.motorcycle_cc,
                       p.starting_city,
                       p.preferred_destinations,
                       p.typical_distance,
                       p.max_budget,
                       t.id AS trip_id,
                       t.destination AS trip_destination,
                       t.dates AS trip_dates,
                       t.level_required AS trip_level,
                       t.budget AS trip_budget,
                       t.description AS trip_description,
                       t.starting_point AS trip_starting_point,
                       t.distance AS trip_distance,
                       t.duration AS trip_duration,
                       t.meeting_point AS trip_meeting_point,
                       t.rider_count_display AS trip_rider_count,
                       t.status AS trip_status
                FROM trips t
                JOIN users u ON t.creator_id = u.id
                LEFT JOIN rider_profiles p ON u.id = p.user_id
                WHERE t.id = :id
                LIMIT 1
            ');
            $tripStmt->execute(['id' => $id]);
            $r = $tripStmt->fetch(PDO::FETCH_ASSOC);
        }

        if (!$r) {
            Response::error('Rider not found', 404);
        }

        $userIdStr = (string)$r['user_id'];
        $dest = !empty($r['trip_destination']) ? (string)$r['trip_destination'] : (!empty($r['preferred_destinations']) ? trim(explode(',', (string)$r['preferred_destinations'])[0]) : 'Scenic Hill Route');
        $dates = !empty($r['trip_dates']) ? (string)$r['trip_dates'] : 'Upcoming Weekend';
        $exp = !empty($r['riding_experience']) ? (string)$r['riding_experience'] : (!empty($r['trip_level']) ? (string)$r['trip_level'] : 'Intermediate');
        $budget = !empty($r['trip_budget']) ? (int)$r['trip_budget'] : (!empty($r['max_budget']) ? (int)$r['max_budget'] : 3000);
        $startPoint = !empty($r['trip_starting_point']) ? (string)$r['trip_starting_point'] : (!empty($r['starting_city']) ? (string)$r['starting_city'] : (!empty($r['city_state']) ? (string)$r['city_state'] : 'Chennai'));
        $desc = !empty($r['trip_description']) ? (string)$r['trip_description'] : (!empty($r['bio']) ? (string)$r['bio'] : (!empty($r['motorcycle_brand_model']) ? "Riding {$r['motorcycle_brand_model']}. Looking for ride partners." : 'Motorcycle road trip enthusiast.'));

        $formatted = [
            'id' => $userIdStr,
            'name' => !empty($r['name']) ? (string)$r['name'] : 'Rider ' . $userIdStr,
            'destination' => $dest,
            'dates' => $dates,
            'level' => $exp,
            'budget' => $budget,
            'description' => $desc,
            'startingPoint' => $startPoint,
            'distance' => !empty($r['trip_distance']) ? (string)$r['trip_distance'] : (!empty($r['typical_distance']) ? (string)$r['typical_distance'] : '150 km'),
            'duration' => !empty($r['trip_duration']) ? (string)$r['trip_duration'] : 'Weekend (2-3 days)',
            'meetingPoint' => !empty($r['trip_meeting_point']) ? (string)$r['trip_meeting_point'] : ($startPoint . ' Highway Point'),
            'riderCount' => !empty($r['trip_rider_count']) ? (string)$r['trip_rider_count'] : '1 rider',
            'avatarUrl' => !empty($r['avatar_url']) ? (string)$r['avatar_url'] : 'ic_avatar_1',
            'isVerified' => (bool)($r['is_verified'] ?? false),
            'status' => 'open'
        ];

        Response::success($formatted, 'Rider details retrieved');
    }
}

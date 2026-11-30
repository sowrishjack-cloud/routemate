<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use PDO;

class HomeController {
    public function getFeed(): void {
        $db = Database::getConnection();

        // 1. Popular Destinations (Rich Mountain & Travel Data)
        $destStmt = $db->query('
            SELECT id,
                   name,
                   subtitle,
                   description,
                   image_tag AS imageRes,
                   state,
                   region,
                   category,
                   latitude,
                   longitude,
                   altitude_meters AS altitudeMeters,
                   difficulty,
                   recommended_seasons AS recommendedSeasons,
                   permit_required AS permitRequired,
                   image_url AS imageUrl,
                   is_featured AS isFeatured
            FROM popular_destinations
            ORDER BY popularity_score DESC, altitude_meters DESC
            LIMIT 25
        ');
        $destinations = $destStmt->fetchAll(PDO::FETCH_ASSOC);

        // Cast numeric fields
        foreach ($destinations as &$dest) {
            $dest['id'] = (int)$dest['id'];
            $dest['altitudeMeters'] = (int)($dest['altitudeMeters'] ?? 0);
            $dest['latitude'] = isset($dest['latitude']) ? (float)$dest['latitude'] : 0.0;
            $dest['longitude'] = isset($dest['longitude']) ? (float)$dest['longitude'] : 0.0;
            $dest['isFeatured'] = (bool)($dest['isFeatured'] ?? false);
        }
        unset($dest);

        // 2. Recommended Rides (Teams & Trips)
        $ridesStmt = $db->query('
            SELECT id,
                   CONCAT(starting_point, " → ", destination) AS route,
                   dates AS date,
                   distance,
                   budget,
                   CONCAT(members, " / ", target, " riders") AS riders,
                   destination,
                   starting_point AS startingPoint,
                   duration,
                   meeting_point AS meetingPoint,
                   name AS title
            FROM teams
            WHERE status IN ("open", "active")
            UNION ALL
            SELECT id,
                   CONCAT(starting_point, " → ", destination) AS route,
                   dates AS date,
                   distance,
                   budget,
                   rider_count_display AS riders,
                   destination,
                   starting_point AS startingPoint,
                   duration,
                   meeting_point AS meetingPoint,
                   title
            FROM trips
            WHERE status = "open" AND id NOT IN (SELECT id FROM teams)
            ORDER BY id DESC
            LIMIT 6
        ');
        $recommendedRides = $ridesStmt->fetchAll(PDO::FETCH_ASSOC);

        $geocoding = new \RouteMate\Services\GeocodingService();
        $geocoding->repairStoredCoordinatePlaces($db);

        foreach ($recommendedRides as &$ride) {
            $routeParts = $geocoding->formatRouteDisplay(
                $ride['startingPoint'] ?? '',
                $ride['destination'] ?? '',
                $ride['route'] ?? null
            );
            $ride['startingPoint'] = $routeParts['startingPoint'];
            $ride['destination'] = $routeParts['destination'];
            $ride['route'] = $routeParts['route'];
            if (!empty($ride['meetingPoint'])) {
                $ride['meetingPoint'] = $geocoding->sanitizePlaceLabel((string)$ride['meetingPoint'], $routeParts['startingPoint']);
            }
            if (!empty($ride['title']) && $geocoding->isRawCoordinateOrId((string)$ride['title'])) {
                $ride['title'] = $routeParts['route'];
            }
        }
        unset($ride);

        // 3. Nearby Riders (Real registered users with valid rider profiles who opted into discovery)
        $currentUser = AuthMiddleware::authenticate(true);
        $currentUserId = $currentUser ? (int)$currentUser['id'] : 0;

        if ($currentUserId > 0) {
            $riderSql = '
                SELECT u.id,
                       u.full_name AS name,
                       u.avatar_url,
                       u.is_verified,
                       p.riding_experience AS experience,
                       p.years_experience,
                       p.motorcycle_brand_model,
                       p.share_live_location,
                       CASE WHEN p.share_live_location = 1 THEN COALESCE(p.starting_city, u.city_state, "") ELSE "" END AS location,
                       COALESCE(t.destination, SUBSTRING_INDEX(p.preferred_destinations, ",", 1), "") AS destination,
                       COALESCE(t.id, 0) AS tripId,
                       COALESCE(t.title, "") AS title,
                       COALESCE(t.dates, "") AS dates,
                       COALESCE(t.distance, p.typical_distance, "") AS distance,
                       COALESCE(t.duration, "") AS duration,
                       COALESCE(t.budget, p.max_budget, 0) AS budget,
                       COALESCE(t.starting_point, p.starting_city, "") AS startingPoint,
                       COALESCE(t.meeting_point, "") AS meetingPoint,
                       COALESCE(t.rider_count_display, "1 rider") AS riderCount,
                       rcr.status AS connection_status,
                       rcr.sender_id AS req_sender_id
                FROM users u
                INNER JOIN rider_profiles p ON p.user_id = u.id
                LEFT JOIN (
                    SELECT * FROM trips WHERE status = "open" ORDER BY id DESC
                ) t ON t.creator_id = u.id
                LEFT JOIN (
                    SELECT r1.id, r1.sender_id, r1.receiver_id, r1.status
                    FROM rider_connection_requests r1
                    INNER JOIN (
                        SELECT MAX(id) AS max_id
                        FROM rider_connection_requests
                        WHERE sender_id = :cuid1 OR receiver_id = :cuid2
                        GROUP BY CASE WHEN sender_id = :cuid3 THEN receiver_id ELSE sender_id END
                    ) r2 ON r1.id = r2.max_id
                ) rcr ON (rcr.sender_id = u.id OR rcr.receiver_id = u.id)
                WHERE p.is_open_to_teams = 1
                  AND p.profile_completed = 1
                  AND u.id != :exclude_uid
                GROUP BY u.id
                ORDER BY u.id DESC
                LIMIT 50
            ';
            $riderParams = [
                'cuid1' => $currentUserId,
                'cuid2' => $currentUserId,
                'cuid3' => $currentUserId,
                'exclude_uid' => $currentUserId
            ];
        } else {
            $riderSql = '
                SELECT u.id,
                       u.full_name AS name,
                       u.avatar_url,
                       u.is_verified,
                       p.riding_experience AS experience,
                       p.years_experience,
                       p.motorcycle_brand_model,
                       p.share_live_location,
                       CASE WHEN p.share_live_location = 1 THEN COALESCE(p.starting_city, u.city_state, "") ELSE "" END AS location,
                       COALESCE(t.destination, SUBSTRING_INDEX(p.preferred_destinations, ",", 1), "") AS destination,
                       COALESCE(t.id, 0) AS tripId,
                       COALESCE(t.title, "") AS title,
                       COALESCE(t.dates, "") AS dates,
                       COALESCE(t.distance, p.typical_distance, "") AS distance,
                       COALESCE(t.duration, "") AS duration,
                       COALESCE(t.budget, p.max_budget, 0) AS budget,
                       COALESCE(t.starting_point, p.starting_city, "") AS startingPoint,
                       COALESCE(t.meeting_point, "") AS meetingPoint,
                       COALESCE(t.rider_count_display, "1 rider") AS riderCount,
                       "none" AS connection_status,
                       0 AS req_sender_id
                FROM users u
                INNER JOIN rider_profiles p ON p.user_id = u.id
                LEFT JOIN (
                    SELECT * FROM trips WHERE status = "open" ORDER BY id DESC
                ) t ON t.creator_id = u.id
                WHERE p.is_open_to_teams = 1
                  AND p.profile_completed = 1
                GROUP BY u.id
                ORDER BY u.id DESC
                LIMIT 50
            ';
            $riderParams = [];
        }

        $ridersStmt = $db->prepare($riderSql);
        $ridersStmt->execute($riderParams);
        $rawNearby = $ridersStmt->fetchAll(PDO::FETCH_ASSOC);

        $nearbyRiders = array_map(function($r) use ($currentUserId, $geocoding) {
            $status = 'none';
            if (!empty($r['connection_status'])) {
                if ($r['connection_status'] === 'accepted') {
                    $status = 'accepted';
                } elseif ($r['connection_status'] === 'pending') {
                    $status = ((int)$r['req_sender_id'] === $currentUserId) ? 'pending' : 'received';
                } elseif ($r['connection_status'] === 'rejected') {
                    $status = 'rejected';
                }
            }

            $cleanLocation = !empty($r['location'])
                ? $geocoding->sanitizePlaceLabel((string)$r['location'], 'Location unavailable')
                : null;
            $cleanStart = !empty($r['startingPoint'])
                ? $geocoding->sanitizePlaceLabel((string)$r['startingPoint'], 'Starting location unavailable')
                : 'Starting location unavailable';
            $cleanDest = !empty($r['destination'])
                ? $geocoding->sanitizePlaceLabel((string)$r['destination'], 'Destination unavailable')
                : null;
            $cleanMeeting = !empty($r['meetingPoint'])
                ? $geocoding->sanitizePlaceLabel((string)$r['meetingPoint'], $cleanStart)
                : '';

            return [
                'id' => (int)$r['id'],
                'name' => (string)$r['name'],
                'experience' => !empty($r['experience']) ? (string)$r['experience'] : 'Intermediate',
                'motorcycle_model' => !empty($r['motorcycle_brand_model']) ? (string)$r['motorcycle_brand_model'] : null,
                'location' => $cleanLocation,
                'destination' => $cleanDest,
                'avatarRes' => !empty($r['avatar_url']) ? (string)$r['avatar_url'] : 'ic_avatar_1',
                'avatar_url' => !empty($r['avatar_url']) ? (string)$r['avatar_url'] : null,
                'connection_status' => $status,
                'is_verified' => (bool)($r['is_verified'] ?? false),
                'tripId' => (int)$r['tripId'],
                'title' => !empty($r['title']) && !$geocoding->isRawCoordinateOrId((string)$r['title']) ? (string)$r['title'] : ($cleanDest ?: 'Ride'),
                'dates' => (string)$r['dates'],
                'distance' => (string)$r['distance'],
                'duration' => (string)$r['duration'],
                'budget' => (int)$r['budget'],
                'startingPoint' => $cleanStart,
                'meetingPoint' => $cleanMeeting,
                'riderCount' => (string)$r['riderCount']
            ];
        }, $rawNearby);

        Response::success([
            'destinations' => $destinations,
            'recommended_rides' => $recommendedRides,
            'nearby_riders' => $nearbyRiders
        ], 'Home screen feed retrieved');
    }
}

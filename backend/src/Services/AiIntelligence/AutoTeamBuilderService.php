<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class AutoTeamBuilderService {
    public function buildRecommendations(
        int $currentUserId,
        string $destination,
        string $startingCity,
        string $travelDates,
        int $maxBudget,
        string $preferredStyle,
        string $experienceLevel,
        int $maxRiders = 5
    ): array {
        $db = Database::getConnection();
        $cap = max(2, min(12, $maxRiders));
        $destLower = strtolower(trim($destination));
        $cityLower = strtolower(trim($startingCity));
        $datesLower = strtolower(trim($travelDates));

        // Fetch existing teams for duplicate avoidance & conflicting commitments
        $existingStmt = $db->query('SELECT id, name, destination, starting_point, dates FROM teams WHERE status IN ("open", "full", "active")');
        $existingTeams = $existingStmt->fetchAll(PDO::FETCH_ASSOC);

        $committedStmt = $db->prepare('
            SELECT DISTINCT tm.user_id, t.dates, t.destination
            FROM team_members tm
            JOIN teams t ON tm.team_id = t.id
            WHERE tm.status = "approved" AND t.status IN ("open", "full", "active")
        ');
        $committedStmt->execute();
        $committedRows = $committedStmt->fetchAll(PDO::FETCH_ASSOC);
        $busyUserIds = [];
        foreach ($committedRows as $cr) {
            if ($datesLower !== '' && stripos((string)$cr['dates'], $travelDates) !== false) {
                $busyUserIds[] = (int)$cr['user_id'];
            }
        }

        // Fetch all real open registered riders excluding caller and conflicting busy riders
        $sql = '
            SELECT u.id AS user_id, u.full_name, u.avatar_url, u.city_state, u.is_verified,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience, p.riding_styles,
                   p.starting_city, p.preferred_destinations, p.min_budget, p.max_budget, p.is_willing_to_mentor
            FROM users u
            JOIN rider_profiles p ON u.id = p.user_id
            WHERE u.id != :uid AND p.profile_completed = 1 AND p.is_open_to_teams = 1
            ORDER BY u.is_verified DESC, p.years_experience DESC
            LIMIT 60
        ';
        $stmt = $db->prepare($sql);
        $stmt->execute(['uid' => $currentUserId]);
        $riders = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $expMap = ['beginner' => 1, 'intermediate' => 2, 'experienced' => 3];
        $reqExpNum = $expMap[strtolower($experienceLevel)] ?? 2;

        $scoredPool = [];
        foreach ($riders as $r) {
            $uid = (int)$r['user_id'];
            if (in_array($uid, $busyUserIds, true)) continue;

            $rDest = strtolower((string)($r['preferred_destinations'] ?? ''));
            $rCity = strtolower((string)($r['starting_city'] ?? $r['city_state'] ?? ''));
            $rBudget = (int)($r['max_budget'] ?? 5000);
            $rStyles = strtolower((string)($r['riding_styles'] ?? ''));
            $rExpStr = (string)($r['riding_experience'] ?? 'Intermediate');
            $rExpNum = $expMap[strtolower($rExpStr)] ?? 2;
            $rCc = (int)($r['motorcycle_cc'] ?? 350);

            $destScore = ($destLower === '' || ($rDest !== '' && (str_contains($rDest, $destLower) || str_contains($destLower, $rDest)))) ? 1.0 : 0.35;
            $cityScore = ($cityLower === '' || ($rCity !== '' && (str_contains($rCity, $cityLower) || str_contains($cityLower, $rCity)))) ? 1.0 : 0.35;
            $budgetDiff = abs($rBudget - max(500, $maxBudget)) / max(500, $rBudget, $maxBudget);
            $budgetScore = max(0.0, 1.0 - $budgetDiff);
            $styleScore = ($preferredStyle === '' || ($rStyles !== '' && str_contains($rStyles, strtolower($preferredStyle)))) ? 1.0 : 0.45;
            $expCompat = 1.0 - (abs($rExpNum - $reqExpNum) / 2.0);
            $ccScore = max(0.0, 1.0 - (abs($rCc - 350) / 700.0));

            $sim = ($destScore * 0.28) + ($budgetScore * 0.22) + ($cityScore * 0.20) + ($expCompat * 0.15) + ($styleScore * 0.10) + ($ccScore * 0.05);

            $scoredPool[] = [
                'user_id' => $uid,
                'full_name' => (string)$r['full_name'],
                'city' => !empty($r['starting_city']) ? (string)$r['starting_city'] : (string)($r['city_state'] ?? 'India'),
                'motorcycle' => !empty($r['motorcycle_brand_model']) ? (string)$r['motorcycle_brand_model'] : 'Motorcycle',
                'motorcycle_cc' => $rCc,
                'experience' => $rExpStr,
                'exp_num' => $rExpNum,
                'budget' => $rBudget,
                'is_verified' => (bool)$r['is_verified'],
                'similarity' => $sim
            ];
        }

        usort($scoredPool, fn($a, $b) => $b['similarity'] <=> $a['similarity']);

        if (empty($scoredPool)) {
            return [
                'recommended_teams' => [],
                'message' => 'No open available riders matched without schedule conflicts.'
            ];
        }

        // Partition into experience-balanced clusters of size <= ($cap - 1) so user + cluster <= maxRiders
        $seatsPerCluster = max(1, $cap - 1);
        $clusters = [];

        $experiencedPool = array_values(array_filter($scoredPool, fn($x) => $x['exp_num'] === 3));
        $otherPool = array_values(array_filter($scoredPool, fn($x) => $x['exp_num'] < 3));

        $teamIdx = 1;
        while ((!empty($experiencedPool) || !empty($otherPool)) && $teamIdx <= 3) {
            $members = [];
            // Ensure at least 1 Experienced mentor per cluster if available
            if (!empty($experiencedPool)) {
                $members[] = array_shift($experiencedPool);
            }
            while (count($members) < $seatsPerCluster && !empty($otherPool)) {
                $members[] = array_shift($otherPool);
            }
            while (count($members) < $seatsPerCluster && !empty($experiencedPool)) {
                $members[] = array_shift($experiencedPool);
            }

            if (empty($members)) break;

            $avgSim = array_sum(array_column($members, 'similarity')) / count($members);
            $hasExp = count(array_filter($members, fn($m) => $m['exp_num'] === 3)) > 0;
            $hasBegOrInt = count(array_filter($members, fn($m) => $m['exp_num'] < 3)) > 0;

            $reasons = [];
            $reasons[] = 'Compatible budgets around ₹' . number_format((float)$maxBudget);
            if ($cityLower !== '') $reasons[] = "Clustered near starting city {$startingCity}";
            if ($hasExp && $hasBegOrInt) {
                $reasons[] = 'Balanced mix of experienced & intermediate/beginner riders';
            } else {
                $reasons[] = 'Aligned riding experience & bike CC pacing';
            }

            // Duplicate team name avoidance
            $proposedName = "{$startingCity} → {$destination} AI Squad #{$teamIdx}";
            foreach ($existingTeams as $et) {
                if (strcasecmp((string)$et['name'], $proposedName) === 0) {
                    $proposedName .= ' (' . substr((string)time(), -3) . ')';
                }
            }

            $clusters[] = [
                'team_name' => $proposedName,
                'destination' => $destination ?: 'Open Route',
                'starting_city' => $startingCity ?: 'Chennai',
                'travel_dates' => $travelDates ?: 'Flexible Dates',
                'budget' => $maxBudget,
                'total_riders' => count($members) + 1,
                'max_capacity' => $cap,
                'compatibility_percentage' => (int)round(min(97, max(55, $avgSim * 100))),
                'reasons' => $reasons,
                'members' => $members
            ];
            $teamIdx++;
        }

        return [
            'recommended_teams' => $clusters,
            'message' => 'Generated ' . count($clusters) . ' experience-balanced team suggestion(s) for review.'
        ];
    }
}

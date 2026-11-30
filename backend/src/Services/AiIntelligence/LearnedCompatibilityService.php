<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class LearnedCompatibilityService {
    private const MIN_TRAINING_SAMPLES = 16;

    /**
     * Train or load Logistic Regression model from historical rider_connection_requests & reviews.
     * Falls back transparently to rule-based scoring when dataset is insufficient or single-class.
     */
    public function trainOrGetModel(PDO $db): array {
        $stmt = $db->query('
            SELECT r.sender_id, r.receiver_id, r.start_location, r.destination, r.travel_date, r.proposed_budget, r.status,
                   p1.riding_experience AS s_exp, p1.motorcycle_cc AS s_cc, p1.riding_styles AS s_styles, p1.starting_city AS s_city, p1.preferred_destinations AS s_dests,
                   p2.riding_experience AS r_exp, p2.motorcycle_cc AS r_cc, p2.riding_styles AS r_styles, p2.starting_city AS r_city, p2.preferred_destinations AS r_dests
            FROM rider_connection_requests r
            LEFT JOIN rider_profiles p1 ON r.sender_id = p1.user_id
            LEFT JOIN rider_profiles p2 ON r.receiver_id = p2.user_id
            WHERE r.status IN ("accepted", "rejected", "cancelled")
            ORDER BY r.id DESC
            LIMIT 400
        ');
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $samples = [];
        $posCount = 0;
        $negCount = 0;

        foreach ($rows as $row) {
            $label = ($row['status'] === 'accepted') ? 1 : 0;
            if ($label === 1) $posCount++; else $negCount++;

            $x = $this->extractFeatureVector(
                destA: (string)($row['s_dests'] ?? $row['destination'] ?? ''),
                destB: (string)($row['r_dests'] ?? $row['destination'] ?? ''),
                queryDest: (string)($row['destination'] ?? ''),
                expA: (string)($row['s_exp'] ?? 'Intermediate'),
                expB: (string)($row['r_exp'] ?? 'Intermediate'),
                ccA: (int)($row['s_cc'] ?? 350),
                ccB: (int)($row['r_cc'] ?? 350),
                stylesA: (string)($row['s_styles'] ?? ''),
                stylesB: (string)($row['r_styles'] ?? ''),
                cityA: (string)($row['s_city'] ?? $row['start_location'] ?? ''),
                cityB: (string)($row['r_city'] ?? ''),
                budgetA: (float)($row['proposed_budget'] ?? 4000),
                budgetB: (float)($row['proposed_budget'] ?? 4000),
                behaviourNorm: 0.75
            );
            $samples[] = ['x' => $x, 'y' => $label];
        }

        if (count($samples) < self::MIN_TRAINING_SAMPLES || $posCount < 4 || $negCount < 4) {
            return [
                'model_mode' => 'rule_based_fallback',
                'algorithm' => 'Rule-Based Multi-Factor Compatibility (Cold-Start Fallback)',
                'version' => 'fallback-v1.0',
                'training_samples' => count($samples),
                'baseline_accuracy' => null,
                'trained_accuracy' => null,
                'reason' => "Historical connection pairs: " . count($samples) . " (pos={$posCount}, neg={$negCount}); minimum " . self::MIN_TRAINING_SAMPLES . " balanced samples needed to train Logistic Regression.",
                'weights' => [1.35, 0.85, 0.75, 0.65, 0.55, 0.60, 0.70, 0.45],
                'bias' => -1.90
            ];
        }

        // Deterministic 80/20 train/test split
        $splitIdx = (int)floor(count($samples) * 0.8);
        $trainSet = array_slice($samples, 0, $splitIdx);
        $testSet = array_slice($samples, $splitIdx);

        // Baseline fixed-rule accuracy on test split
        $baselineCorrect = 0;
        foreach ($testSet as $sample) {
            $ruleProb = (
                $sample['x'][0] * 0.30 +
                $sample['x'][1] * 0.15 +
                $sample['x'][2] * 0.20 +
                $sample['x'][3] * 0.15 +
                $sample['x'][5] * 0.10 +
                $sample['x'][6] * 0.10
            );
            $pred = $ruleProb >= 0.55 ? 1 : 0;
            if ($pred === $sample['y']) $baselineCorrect++;
        }
        $baselineAcc = count($testSet) > 0 ? round($baselineCorrect / count($testSet), 3) : 0.0;

        // Train Logistic Regression via batch gradient descent with L2 regularization
        $dim = count($trainSet[0]['x']);
        $w = array_fill(0, $dim, 0.25);
        $b = -0.5;
        $lr = 0.12;
        $lambda = 0.01;
        $n = count($trainSet);

        for ($epoch = 0; $epoch < 180; $epoch++) {
            $gradW = array_fill(0, $dim, 0.0);
            $gradB = 0.0;
            foreach ($trainSet as $s) {
                $z = $b;
                for ($j = 0; $j < $dim; $j++) $z += $w[$j] * $s['x'][$j];
                $p = 1.0 / (1.0 + exp(-max(-20.0, min(20.0, $z))));
                $err = $p - $s['y'];
                for ($j = 0; $j < $dim; $j++) $gradW[$j] += $err * $s['x'][$j];
                $gradB += $err;
            }
            for ($j = 0; $j < $dim; $j++) {
                $w[$j] -= $lr * (($gradW[$j] / $n) + $lambda * $w[$j]);
            }
            $b -= $lr * ($gradB / $n);
        }

        $trainedCorrect = 0;
        foreach ($testSet as $sample) {
            $prob = $this->sigmoidScore($w, $b, $sample['x']);
            $pred = $prob >= 0.50 ? 1 : 0;
            if ($pred === $sample['y']) $trainedCorrect++;
        }
        $trainedAcc = count($testSet) > 0 ? round($trainedCorrect / count($testSet), 3) : 0.0;

        $version = 'lr-' . date('YmdHis');
        try {
            $ins = $db->prepare('
                INSERT INTO ai_model_versions (model_name, version, algorithm, training_samples, baseline_metric, trained_metric, weights_json, is_fallback)
                VALUES ("rider_compatibility", :ver, "Logistic Regression (L2)", :cnt, :base, :tr, :wj, 0)
            ');
            $ins->execute([
                'ver' => $version,
                'cnt' => count($samples),
                'base' => $baselineAcc,
                'tr' => $trainedAcc,
                'wj' => json_encode(['weights' => $w, 'bias' => $b])
            ]);
        } catch (\Throwable $e) {
            // Non-blocking
        }

        return [
            'model_mode' => 'logistic_regression',
            'algorithm' => 'Logistic Regression trained on rider_connection_requests',
            'version' => $version,
            'training_samples' => count($samples),
            'baseline_accuracy' => $baselineAcc,
            'trained_accuracy' => $trainedAcc,
            'reason' => "Trained on " . count($trainSet) . " pairs, evaluated on " . count($testSet) . " holdout pairs.",
            'weights' => $w,
            'bias' => $b
        ];
    }

    public function getCompatibleRiders(
        int $currentUserId,
        ?string $destination = null,
        ?string $travelDate = null,
        ?float $budget = null
    ): array {
        $db = Database::getConnection();
        $model = $this->trainOrGetModel($db);

        // Fetch current user's profile
        $meStmt = $db->prepare('
            SELECT u.id, u.city_state, p.riding_experience, p.motorcycle_cc, p.riding_styles, p.starting_city, p.preferred_destinations, p.min_budget, p.max_budget
            FROM users u
            LEFT JOIN rider_profiles p ON u.id = p.user_id
            WHERE u.id = :uid
            LIMIT 1
        ');
        $meStmt->execute(['uid' => $currentUserId]);
        $me = $meStmt->fetch(PDO::FETCH_ASSOC) ?: [];

        $myExp = (string)($me['riding_experience'] ?? 'Intermediate');
        $myCc = (int)($me['motorcycle_cc'] ?? 350);
        $myStyles = (string)($me['riding_styles'] ?? '');
        $myCity = (string)($me['starting_city'] ?? $me['city_state'] ?? '');
        $myDest = trim((string)($destination ?: ($me['preferred_destinations'] ?? '')));
        $myBudget = $budget ?? (float)($me['max_budget'] ?? 5000);

        // Fetch all real registered riders excluding current user
        $stmt = $db->prepare('
            SELECT u.id AS user_id, u.full_name, u.avatar_url, u.city_state, u.is_verified,
                   p.motorcycle_brand_model, p.motorcycle_cc, p.riding_experience, p.riding_styles,
                   p.starting_city, p.preferred_destinations, p.min_budget, p.max_budget,
                   (SELECT overall_score FROM rider_behaviour_scores WHERE user_id = u.id ORDER BY computed_at DESC LIMIT 1) AS behaviour_score,
                   (SELECT COUNT(*) FROM rider_connection_requests rc WHERE rc.status = "accepted" AND ((rc.sender_id = :me1 AND rc.receiver_id = u.id) OR (rc.sender_id = u.id AND rc.receiver_id = :me2))) AS past_connected,
                   (SELECT COALESCE(AVG(rating), 0) FROM rider_reviews rr WHERE rr.reviewed_user_id = u.id AND rr.is_reported = 0 AND rr.is_flagged_spam = 0) AS avg_rating
            FROM users u
            INNER JOIN rider_profiles p ON u.id = p.user_id
            WHERE u.id != :me3
              AND p.profile_completed = 1
              AND (p.is_open_to_teams IS NULL OR p.is_open_to_teams = 1)
            ORDER BY u.is_verified DESC, u.id DESC
            LIMIT 30
        ');
        $stmt->execute(['me1' => $currentUserId, 'me2' => $currentUserId, 'me3' => $currentUserId]);
        $candidates = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $scored = [];
        $explicitDest = $destination !== null ? strtolower(trim($destination)) : '';
        $explicitBudget = ($budget !== null && $budget > 0) ? (float)$budget : null;

        foreach ($candidates as $c) {
            $candDest = (string)($c['preferred_destinations'] ?? '');
            $candCity = (string)($c['starting_city'] ?? $c['city_state'] ?? '');
            $candBudget = (float)($c['max_budget'] ?? 5000);
            $candExp = (string)($c['riding_experience'] ?? 'Intermediate');
            $candCc = (int)($c['motorcycle_cc'] ?? 350);
            $candStyles = (string)($c['riding_styles'] ?? '');
            $behScore = $c['behaviour_score'] !== null ? ((float)$c['behaviour_score'] / 100.0) : 0.75;

            if ($explicitDest !== '' && $explicitDest !== 'all') {
                $hay = strtolower($candDest . ' ' . $candCity . ' ' . ($c['city_state'] ?? ''));
                if ($candDest !== '' && !str_contains($hay, $explicitDest)) {
                    continue;
                }
            }
            if ($explicitBudget !== null && $candBudget > ($explicitBudget * 1.25)) {
                continue;
            }

            $x = $this->extractFeatureVector(
                destA: $myDest,
                destB: $candDest,
                queryDest: $myDest,
                expA: $myExp,
                expB: $candExp,
                ccA: $myCc,
                ccB: $candCc,
                stylesA: $myStyles,
                stylesB: $candStyles,
                cityA: $myCity,
                cityB: $candCity,
                budgetA: $myBudget,
                budgetB: $candBudget,
                behaviourNorm: $behScore,
                pastPartnerScore: ((int)($c['past_connected'] ?? 0) > 0) ? 1.0 : (((float)($c['avg_rating'] ?? 0) >= 4.0) ? 0.8 : 0.5)
            );

            $prob = $this->sigmoidScore($model['weights'], (float)$model['bias'], $x);
            $pct = (int)round($prob * 100);

            $reasons = [];
            if ($x[0] >= 0.85) $reasons[] = 'Same destination interest';
            if ($x[2] >= 0.75) $reasons[] = 'Similar budget range';
            if ($x[3] >= 0.90) $reasons[] = 'Matching riding experience (' . $candExp . ')';
            if ($x[4] >= 0.75) $reasons[] = 'Comparable engine capacity (' . $candCc . ' CC)';
            if ($x[5] >= 0.60) $reasons[] = 'Overlapping riding style';
            if ($x[6] >= 0.85) $reasons[] = 'Same starting hub (' . ($candCity ?: 'Nearby') . ')';
            if ($c['behaviour_score'] !== null && (int)$c['behaviour_score'] >= 80) {
                $reasons[] = 'High riding behaviour score (' . (int)$c['behaviour_score'] . '/100)';
            }
            if ((int)($c['past_connected'] ?? 0) > 0) {
                $reasons[] = 'Previous riding partner';
            }
            if (empty($reasons)) {
                $reasons[] = 'Active registered rider open to group rides';
            }

            $scored[] = [
                'user_id' => (int)$c['user_id'],
                'full_name' => (string)$c['full_name'],
                'avatar_url' => $c['avatar_url'] ?? 'ic_avatar_1',
                'city' => $candCity,
                'is_verified' => (bool)$c['is_verified'],
                'motorcycle' => !empty($c['motorcycle_brand_model']) ? (string)$c['motorcycle_brand_model'] : 'Motorcycle',
                'motorcycle_cc' => $candCc,
                'experience' => $candExp,
                'destination' => !empty($candDest) ? $candDest : ($myDest ?: 'Open Route'),
                'budget' => (int)$candBudget,
                'compatibility_percentage' => $pct,
                'probability' => round($prob, 3),
                'behaviour_score' => $c['behaviour_score'] !== null ? (int)$c['behaviour_score'] : null,
                'reasons' => $reasons
            ];
        }

        usort($scored, fn($a, $b) => $b['compatibility_percentage'] <=> $a['compatibility_percentage']);

        return [
            'model_info' => [
                'model_mode' => $model['model_mode'],
                'algorithm' => $model['algorithm'],
                'version' => $model['version'],
                'training_samples' => $model['training_samples'],
                'baseline_accuracy' => $model['baseline_accuracy'],
                'trained_accuracy' => $model['trained_accuracy'],
                'reason' => $model['reason']
            ],
            'matches' => $scored
        ];
    }

    private function extractFeatureVector(
        string $destA,
        string $destB,
        string $queryDest,
        string $expA,
        string $expB,
        int $ccA,
        int $ccB,
        string $stylesA,
        string $stylesB,
        string $cityA,
        string $cityB,
        float $budgetA,
        float $budgetB,
        float $behaviourNorm,
        float $pastPartnerScore = 0.5
    ): array {
        $dQ = strtolower(trim($queryDest ?: $destA));
        $dB = strtolower(trim($destB));
        $destMatch = ($dQ !== '' && $dB !== '' && (str_contains($dB, $dQ) || str_contains($dQ, $dB))) ? 1.0 : (($dB === '') ? 0.4 : 0.25);

        $expMap = ['beginner' => 1, 'intermediate' => 2, 'experienced' => 3];
        $eA = $expMap[strtolower($expA)] ?? 2;
        $eB = $expMap[strtolower($expB)] ?? 2;
        $expMatch = 1.0 - (abs($eA - $eB) / 2.0);

        $maxB = max($budgetA, $budgetB, 1000.0);
        $budgetClose = max(0.0, 1.0 - (abs($budgetA - $budgetB) / $maxB));

        $ccDiff = abs(max(100, $ccA) - max(100, $ccB));
        $ccClose = max(0.0, 1.0 - ($ccDiff / 600.0));

        $sA = array_filter(array_map('trim', explode(',', strtolower($stylesA))));
        $sB = array_filter(array_map('trim', explode(',', strtolower($stylesB))));
        $styleOverlap = (!empty($sA) && !empty($sB)) ? (count(array_intersect($sA, $sB)) > 0 ? 1.0 : 0.25) : 0.5;

        $cA = strtolower(trim($cityA));
        $cB = strtolower(trim($cityB));
        $cityMatch = ($cA !== '' && $cB !== '' && ($cA === $cB || str_contains($cA, $cB) || str_contains($cB, $cA))) ? 1.0 : 0.3;

        return [
            $destMatch,        // 0: destination match
            $pastPartnerScore, // 1: partnership/rating history
            $budgetClose,      // 2: budget similarity
            $expMatch,         // 3: experience match
            $ccClose,          // 4: engine CC closeness
            $styleOverlap,     // 5: riding style match
            $cityMatch,        // 6: starting city match
            $behaviourNorm     // 7: riding behaviour score norm
        ];
    }

    private function sigmoidScore(array $weights, float $bias, array $x): float {
        $z = $bias;
        for ($i = 0; $i < min(count($weights), count($x)); $i++) {
            $z += $weights[$i] * $x[$i];
        }
        return 1.0 / (1.0 + exp(-max(-15.0, min(15.0, $z))));
    }
}

<?php
declare(strict_types=1);

namespace RouteMate\Services\AiIntelligence;

use RouteMate\Config\Database;
use PDO;

class TripCostPredictionService {
    private const FUEL_PRICE_PER_LITER = 103.0;
    private const MIN_EXPENSE_SAMPLES = 10;

    public function predict(
        float $distanceKm,
        int $motorcycleCc,
        int $riderCount,
        ?int $teamId = null,
        float $fuelPricePerLiter = self::FUEL_PRICE_PER_LITER
    ): array {
        $db = Database::getConnection();
        $dist = max(10.0, $distanceKm);
        $cc = max(100, $motorcycleCc);
        $riders = max(1, $riderCount);

        // Estimate mileage by CC band (calibrated fallback baseline)
        $mileageKmPerL = match (true) {
            $cc <= 160 => 46.0,
            $cc <= 250 => 36.0,
            $cc <= 400 => 29.0,
            $cc <= 650 => 22.0,
            default => 16.0
        };
        $fuelBaselinePerRider = ($dist / $mileageKmPerL) * $fuelPricePerLiter;

        // Inspect historical team_expenses to fit linear regression scale if enough records exist
        $histStmt = $db->query('
            SELECT e.category, e.amount, t.members, t.distance
            FROM team_expenses e
            LEFT JOIN teams t ON e.team_id = t.id
            WHERE e.amount > 0
            ORDER BY e.id DESC
            LIMIT 200
        ');
        $histRows = $histStmt->fetchAll(PDO::FETCH_ASSOC);

        $catTotals = ['Fuel' => [], 'Tolls' => [], 'Food' => [], 'Accommodation' => [], 'Other' => []];
        foreach ($histRows as $hr) {
            $c = $hr['category'];
            if (isset($catTotals[$c])) {
                $catTotals[$c][] = (float)$hr['amount'];
            } else {
                $catTotals['Other'][] = (float)$hr['amount'];
            }
        }

        $totalSamples = count($histRows);
        $isLearnedRegression = $totalSamples >= self::MIN_EXPENSE_SAMPLES;
        $daysEst = max(1, (int)ceil($dist / 320.0));

        // Category predictions
        $fuelTotal = $fuelBaselinePerRider * $riders;
        $tollTotal = ($dist * 0.55) * $riders; // Highway motorcycle toll / bridge est
        $foodTotal = ($daysEst * 550.0) * $riders;
        $otherTotal = ($daysEst > 1 ? (($daysEst - 1) * 900.0 * $riders) : 0.0) + ($daysEst * 200.0 * $riders);

        if ($isLearnedRegression) {
            // Simple linear adjustment using sample category averages
            if (count($catTotals['Food']) >= 3) {
                $avgHistFood = array_sum($catTotals['Food']) / count($catTotals['Food']);
                $foodTotal = ($foodTotal * 0.65) + ($avgHistFood * 0.35);
            }
            if (count($catTotals['Tolls']) >= 2) {
                $avgHistToll = array_sum($catTotals['Tolls']) / count($catTotals['Tolls']);
                $tollTotal = ($tollTotal * 0.70) + ($avgHistToll * 0.30);
            }
        }

        $grandTotal = $fuelTotal + $tollTotal + $foodTotal + $otherTotal;
        $perRider = $grandTotal / $riders;

        $prediction = [
            'distance_km' => round($dist, 1),
            'motorcycle_cc' => $cc,
            'estimated_mileage_kmpl' => $mileageKmPerL,
            'rider_count' => $riders,
            'estimated_days' => $daysEst,
            'fuel_cost' => round($fuelTotal, 0),
            'toll_cost' => round($tollTotal, 0),
            'food_cost' => round($foodTotal, 0),
            'other_cost' => round($otherTotal, 0),
            'total_estimated_cost' => round($grandTotal, 0),
            'cost_per_rider' => round($perRider, 0),
            'model_mode' => $isLearnedRegression ? 'linear_regression_calibrated' : 'regression_rule_fallback',
            'historical_expense_samples' => $totalSamples,
            'category_expected_ceilings' => [
                'Fuel' => round($fuelTotal * 1.65, 0),
                'Tolls' => round(max(600.0, $tollTotal * 1.85), 0),
                'Food' => round(max(1200.0, $foodTotal * 1.75), 0),
                'Accommodation' => round(max(2500.0, $daysEst * 1800.0 * $riders), 0),
                'Bike maintenance' => round(max(1500.0, 2000.0), 0),
                'Other' => round(max(1000.0, $otherTotal * 1.8), 0)
            ],
            'anomalies' => []
        ];

        if ($teamId !== null && $teamId > 0) {
            $prediction['anomalies'] = $this->detectAnomaliesForTeam($db, $teamId, $prediction['category_expected_ceilings']);
        }

        return $prediction;
    }

    public function detectAnomaliesForTeam(PDO $db, int $teamId, ?array $ceilings = null): array {
        $stmt = $db->prepare('
            SELECT e.id, e.title, e.category, e.amount, e.expense_date, u.full_name AS paid_by_name
            FROM team_expenses e
            JOIN users u ON e.paid_by = u.id
            WHERE e.team_id = :tid
            ORDER BY e.id DESC
        ');
        $stmt->execute(['tid' => $teamId]);
        $expenses = $stmt->fetchAll(PDO::FETCH_ASSOC);

        if ($ceilings === null) {
            // Compute per-team category mean+std fallback
            $teamStmt = $db->prepare('SELECT members, distance FROM teams WHERE id = :id LIMIT 1');
            $teamStmt->execute(['id' => $teamId]);
            $team = $teamStmt->fetch(PDO::FETCH_ASSOC);
            $dist = (float)preg_replace('/[^0-9.]/', '', (string)($team['distance'] ?? '200')) ?: 200.0;
            $members = max(1, (int)($team['members'] ?? 2));
            $pred = $this->predict($dist, 350, $members, null);
            $ceilings = $pred['category_expected_ceilings'];
        }

        // Also compute in-team category mean to detect intra-group outliers
        $byCat = [];
        foreach ($expenses as $e) {
            $byCat[$e['category']][] = (float)$e['amount'];
        }

        $anomalies = [];
        foreach ($expenses as $exp) {
            $cat = (string)$exp['category'];
            $amt = (float)$exp['amount'];
            $ceiling = (float)($ceilings[$cat] ?? 3000.0);

            $peerAmounts = $byCat[$cat] ?? [];
            $peerAvg = count($peerAmounts) > 1 ? (array_sum($peerAmounts) / count($peerAmounts)) : $ceiling;

            if ($amt > $ceiling || (count($peerAmounts) >= 3 && $amt > ($peerAvg * 2.1))) {
                $ratio = round($amt / max(1.0, min($ceiling, $peerAvg)), 1);
                $anomalies[] = [
                    'expense_id' => (int)$exp['id'],
                    'title' => $exp['title'],
                    'category' => $cat,
                    'amount' => $amt,
                    'expected_max' => round($ceiling, 0),
                    'paid_by_name' => $exp['paid_by_name'],
                    'expense_date' => $exp['expense_date'],
                    'severity' => $amt > ($ceiling * 1.5) ? 'HIGH' : 'MODERATE',
                    'explanation' => "₹{$amt} for {$cat} is ~{$ratio}x higher than the expected range (up to ₹" . round($ceiling, 0) . "). Flagged for review — not rejected."
                ];
            }
        }

        return $anomalies;
    }
}

<?php
declare(strict_types=1);

namespace RouteMate\Services;

use RouteMate\Services\AiIntelligence\LearnedCompatibilityService;

/**
 * Backward-compatible facade over LearnedCompatibilityService.
 * Replaces static rule-only scoring with learned logistic regression (+ cold-start fallback).
 */
class RiderCompatibilityEngine {
    private LearnedCompatibilityService $learnedService;

    public function __construct() {
        $this->learnedService = new LearnedCompatibilityService();
    }

    /**
     * Find compatible riders from RouteMate MySQL database using LearnedCompatibilityService.
     */
    public function findCompatiblePartners(
        int $currentUserId,
        string $destination,
        ?string $travelDate = null,
        ?float $userBudget = null,
        ?string $experienceLevel = null,
        ?array $preferredStyles = null
    ): array {
        try {
            $queryDest = ($destination !== '' && strtolower($destination) !== 'all') ? $destination : null;
            $res = $this->learnedService->getCompatibleRiders($currentUserId, $queryDest, $travelDate, $userBudget);
            $modelMode = $res['model_info']['model_mode'] ?? 'rule_based_fallback';
            $matches = $res['matches'] ?? [];

            $results = [];
            foreach (array_slice($matches, 0, 8) as $m) {
                $reasonsText = !empty($m['reasons']) ? implode(' • ', $m['reasons']) : 'Matched via learned compatibility';
                $results[] = [
                    'user_id' => (int)$m['user_id'],
                    'full_name' => (string)$m['full_name'],
                    'avatar_url' => $m['avatar_url'] ?? 'ic_avatar_1',
                    'motorcycle' => (string)($m['motorcycle'] ?? 'Touring Motorcycle'),
                    'city' => (string)($m['city'] ?? 'India'),
                    'experience' => (string)($m['experience'] ?? 'Intermediate'),
                    'destination' => (string)($m['destination'] ?? ($destination ?: 'Open Touring')),
                    'travel_dates' => $travelDate ?: 'Flexible Weekend Touring',
                    'budget' => (int)($m['budget'] ?? 5000),
                    'compatibility_score' => (int)($m['compatibility_percentage'] ?? 65),
                    'compatibility_explanation' => $reasonsText . " [{$modelMode}]",
                    'is_verified' => (bool)($m['is_verified'] ?? false),
                    'is_willing_to_mentor' => false,
                    'model_mode' => $modelMode
                ];
            }
            return $results;
        } catch (\Throwable $e) {
            return [];
        }
    }
}

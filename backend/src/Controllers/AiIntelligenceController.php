<?php
declare(strict_types=1);

namespace RouteMate\Controllers;

use RouteMate\Config\Database;
use RouteMate\Helpers\Response;
use RouteMate\Middleware\AuthMiddleware;
use RouteMate\Services\AiIntelligence\LearnedCompatibilityService;
use RouteMate\Services\AiIntelligence\BestTimeToRideService;
use RouteMate\Services\AiIntelligence\TripCostPredictionService;
use RouteMate\Services\AiIntelligence\RidingBehaviourService;
use RouteMate\Services\AiIntelligence\AutoTeamBuilderService;
use RouteMate\Services\AiIntelligence\TrustAndSafetyService;
use RouteMate\Services\AiIntelligence\MeetingPointPredictionService;

class AiIntelligenceController {

    public function compatibility(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;

        $dest = isset($input['destination']) ? trim((string)$input['destination']) : null;
        $date = isset($input['travel_date']) ? trim((string)$input['travel_date']) : null;
        $budget = isset($input['budget']) && is_numeric($input['budget']) ? (float)$input['budget'] : null;

        $service = new LearnedCompatibilityService();
        $result = $service->getCompatibleRiders($userId, $dest, $date, $budget);
        Response::success($result, 'Learned compatibility predictions computed');
    }

    public function bestTimeToRide(): void {
        AuthMiddleware::authenticate(false);
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $destination = trim((string)($input['destination'] ?? 'Ooty'));
        if ($destination === '') {
            Response::error('Destination is required', 422);
        }

        $service = new BestTimeToRideService();
        $result = $service->predict($destination);
        Response::success($result, 'Best-time-to-ride forecast computed');
    }

    public function tripCostPrediction(): void {
        AuthMiddleware::authenticate(false);
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;

        $distanceKm = isset($input['distance_km']) && is_numeric($input['distance_km']) ? (float)$input['distance_km'] : 250.0;
        $cc = isset($input['motorcycle_cc']) && is_numeric($input['motorcycle_cc']) ? (int)$input['motorcycle_cc'] : 350;
        $riders = isset($input['rider_count']) && is_numeric($input['rider_count']) ? (int)$input['rider_count'] : 2;
        $teamId = isset($input['team_id']) && is_numeric($input['team_id']) ? (int)$input['team_id'] : null;
        $fuelPrice = isset($input['fuel_price']) && is_numeric($input['fuel_price']) ? (float)$input['fuel_price'] : 103.0;

        $service = new TripCostPredictionService();
        $result = $service->predict($distanceKm, $cc, $riders, $teamId, $fuelPrice);
        Response::success($result, 'Trip cost prediction computed');
    }

    public function ridingBehaviourScore(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: $_GET;
        $tripId = isset($input['trip_id']) && is_numeric($input['trip_id']) ? (int)$input['trip_id'] : null;

        $service = new RidingBehaviourService();
        $result = $service->analyzeAndStore($userId, $tripId);
        Response::success($result, 'Riding behaviour score analyzed');
    }

    public function autoTeamBuilder(): void {
        $user = AuthMiddleware::authenticate(false);
        $userId = (int)$user['id'];
        $input = json_decode(file_get_contents('php://input'), true) ?: [];

        $destination = trim((string)($input['destination'] ?? 'Ooty'));
        $startingCity = trim((string)($input['starting_city'] ?? ($user['city_state'] ?? 'Chennai')));
        $dates = trim((string)($input['dates'] ?? 'Upcoming Weekend'));
        $budget = isset($input['budget']) && is_numeric($input['budget']) ? (int)$input['budget'] : 5000;
        $style = trim((string)($input['riding_style'] ?? ''));
        $experience = trim((string)($input['experience_level'] ?? 'Intermediate'));
        $maxRiders = isset($input['max_riders']) && is_numeric($input['max_riders']) ? (int)$input['max_riders'] : 5;

        $service = new AutoTeamBuilderService();
        $result = $service->buildRecommendations(
            currentUserId: $userId,
            destination: $destination,
            startingCity: $startingCity,
            travelDates: $dates,
            maxBudget: $budget,
            preferredStyle: $style,
            experienceLevel: $experience,
            maxRiders: $maxRiders
        );
        Response::success($result, 'Auto team recommendations generated');
    }

    public function riderTrustScore(int $targetUserId): void {
        AuthMiddleware::authenticate(false);
        $service = new TrustAndSafetyService();
        $result = $service->getRiderTrustProfile($targetUserId);
        Response::success($result, 'Rider trust profile computed');
    }

    public function moderationDashboard(): void {
        $user = AuthMiddleware::authenticate(false);
        $isAdmin = (($user['role'] ?? '') === 'admin');
        $service = new TrustAndSafetyService();
        $result = $service->runModerationScan($isAdmin);
        Response::success($result, 'Trust & spam moderation scan completed');
    }

    public function moderationReviewDecision(): void {
        $user = AuthMiddleware::authenticate(false);
        if (($user['role'] ?? '') !== 'admin') {
            Response::error('Admin permission required to approve or reject flagged reviews', 403);
        }
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $reviewId = (int)($input['review_id'] ?? 0);
        $decision = strtolower(trim((string)($input['decision'] ?? 'approve')));
        if ($reviewId <= 0 || !in_array($decision, ['approve', 'reject'], true)) {
            Response::error('Valid review_id and decision (approve/reject) required', 422);
        }

        $ok = (new TrustAndSafetyService())->reviewAction($reviewId, $decision);
        Response::success(['review_id' => $reviewId, 'decision' => $decision, 'updated' => $ok], 'Review moderation decision saved');
    }

    public function moderationProfileDecision(): void {
        $user = AuthMiddleware::authenticate(false);
        if (($user['role'] ?? '') !== 'admin') {
            Response::error('Admin permission required to review flagged profiles', 403);
        }
        $input = json_decode(file_get_contents('php://input'), true) ?: [];
        $flagId = (int)($input['flag_id'] ?? 0);
        $decision = strtolower(trim((string)($input['decision'] ?? 'dismiss')));
        if ($flagId <= 0 || !in_array($decision, ['approve', 'dismiss'], true)) {
            Response::error('Valid flag_id and decision (approve/dismiss) required', 422);
        }

        $ok = (new TrustAndSafetyService())->profileAction($flagId, $decision, (int)$user['id']);
        Response::success(['flag_id' => $flagId, 'decision' => $decision, 'updated' => $ok], 'Profile moderation decision saved');
    }

    public function meetingPointPrediction(int $tripId): void {
        $user = AuthMiddleware::authenticate(false);
        $callerId = (int)$user['id'];

        $service = new MeetingPointPredictionService();
        $result = $service->predictForTrip($tripId, $callerId);
        if (!empty($result['unauthorized'])) {
            Response::error('Unauthorized: Only accepted members of this trip may view arrival predictions.', 403);
        }
        Response::success($result, 'Meeting point arrival & delay predictions computed');
    }
}

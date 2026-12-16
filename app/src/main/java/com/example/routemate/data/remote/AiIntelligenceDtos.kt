package com.example.routemate.data.remote

import com.google.gson.annotations.SerializedName

// 1. Learned Rider Compatibility DTOs

data class AiModelInfoDto(
    @SerializedName("model_mode") val modelMode: String = "rule_based_fallback",
    @SerializedName("algorithm") val algorithm: String = "Rule-Based Multi-Factor Compatibility",
    @SerializedName("version") val version: String = "fallback-v1.0",
    @SerializedName("training_samples") val trainingSamples: Int = 0,
    @SerializedName("baseline_accuracy") val baselineAccuracy: Double? = null,
    @SerializedName("trained_accuracy") val trainedAccuracy: Double? = null,
    @SerializedName("reason") val reason: String = ""
)

data class LearnedMatchRiderDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("city") val city: String = "",
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("is_email_verified") val isEmailVerified: Boolean = false,
    @SerializedName("motorcycle") val motorcycle: String = "",
    @SerializedName("motorcycle_cc") val motorcycleCc: Int = 0,
    @SerializedName("experience") val experience: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("travel_date") val travelDate: String = "",
    @SerializedName("budget") val budget: Int = 0,
    @SerializedName("compatibility_percentage") val compatibilityPercentage: Int = 0,
    @SerializedName("probability") val probability: Double = 0.0,
    @SerializedName("behaviour_score") val behaviourScore: Int? = null,
    @SerializedName("trust_status") val trustStatus: String = "New Rider – Not Enough Feedback",
    @SerializedName("has_sufficient_trust_history") val hasSufficientTrustHistory: Boolean = false,
    @SerializedName("feedback_count") val feedbackCount: Int = 0,
    @SerializedName("positive_count") val positiveCount: Int = 0,
    @SerializedName("neutral_count") val neutralCount: Int = 0,
    @SerializedName("negative_count") val negativeCount: Int = 0,
    @SerializedName("trust_evidence") val trustEvidence: List<String> = emptyList(),
    @SerializedName("trust_needed") val trustNeeded: String? = null,
    @SerializedName("matching_preferences") val matchingPreferences: List<String> = emptyList(),
    @SerializedName("differences") val differences: List<String> = emptyList(),
    @SerializedName("potential_challenges") val potentialChallenges: List<String> = emptyList(),
    @SerializedName("missing_info") val missingInfo: List<String> = emptyList(),
    @SerializedName("explanation") val explanation: String = "",
    @SerializedName("factors_compared") val factorsCompared: Int = 0,
    @SerializedName("reasons") val reasons: List<String> = emptyList()
)

data class LearnedCompatibilityResponseDto(
    @SerializedName("model_info") val modelInfo: AiModelInfoDto = AiModelInfoDto(),
    @SerializedName("matches") val matches: List<LearnedMatchRiderDto> = emptyList()
)

data class FeedbackPartnerDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("motorcycle") val motorcycle: String = "",
    @SerializedName("motorcycle_cc") val motorcycleCc: Int = 0,
    @SerializedName("team_role") val teamRole: String = "Member",
    @SerializedName("already_rated") val alreadyRated: Boolean = false
)

data class TeamFeedbackTargetsResponseDto(
    @SerializedName("team_id") val teamId: Int = 0,
    @SerializedName("team_name") val teamName: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("dates") val dates: String = "",
    @SerializedName("partners") val partners: List<FeedbackPartnerDto> = emptyList()
)

data class CreateFeedbackRequest(
    @SerializedName("reviewed_user_id") val reviewedUserId: Int,
    @SerializedName("team_id") val teamId: Int? = null,
    @SerializedName("rating") val rating: Float,
    @SerializedName("punctuality_rating") val punctualityRating: Int? = null,
    @SerializedName("safety_rating") val safetyRating: Int? = null,
    @SerializedName("cooperation_rating") val cooperationRating: Int? = null,
    @SerializedName("pace_rating") val paceRating: Int? = null,
    @SerializedName("communication_rating") val communicationRating: Int? = null,
    @SerializedName("punctual") val punctual: Boolean? = null,
    @SerializedName("followed_safety") val followedSafety: Boolean? = null,
    @SerializedName("cooperative") val cooperative: Boolean? = null,
    @SerializedName("comfortable_pace") val comfortablePace: Boolean? = null,
    @SerializedName("responsible") val responsible: Boolean? = null,
    @SerializedName("review_text") val reviewText: String
)

data class EligiblePendingPartnerDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("motorcycle") val motorcycle: String = "",
    @SerializedName("motorcycle_cc") val motorcycleCc: Int = 0,
    @SerializedName("team_id") val teamId: Int? = null,
    @SerializedName("team_name") val teamName: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("dates") val dates: String = "",
    @SerializedName("connection_status") val connectionStatus: String = "CONNECTED",
    @SerializedName("feedback_type") val feedbackType: String = "partner_feedback",
    @SerializedName("trust_score") val trustScore: Int? = null,
    @SerializedName("trust_label") val trustLabel: String = "Not enough feedback yet"
)

data class SubmittedFeedbackItemDto(
    @SerializedName("review_id") val reviewId: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("team_id") val teamId: Int? = null,
    @SerializedName("team_name") val teamName: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("dates") val dates: String = "",
    @SerializedName("feedback_type") val feedbackType: String = "partner_feedback",
    @SerializedName("rating") val rating: Double = 0.0,
    @SerializedName("sentiment") val sentiment: String = "neutral",
    @SerializedName("topics") val topics: List<String> = emptyList(),
    @SerializedName("review_text") val reviewText: String = "",
    @SerializedName("created_at") val createdAt: String = ""
)

data class IneligibleConnectionDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("destination") val destination: String = "",
    @SerializedName("reason") val reason: String = ""
)

data class EligibleFeedbackPartnersResponseDto(
    @SerializedName("pending_feedback") val pendingFeedback: List<EligiblePendingPartnerDto> = emptyList(),
    @SerializedName("submitted_feedback") val submittedFeedback: List<SubmittedFeedbackItemDto> = emptyList(),
    @SerializedName("ineligible_connections") val ineligibleConnections: List<IneligibleConnectionDto> = emptyList()
)

data class RiderTrustSummaryDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("trust_score") val trustScore: Int? = null,
    @SerializedName("trust_label") val trustLabel: String = "Not enough feedback yet",
    @SerializedName("has_sufficient_feedback") val hasSufficientFeedback: Boolean = false,
    @SerializedName("feedback_count") val feedbackCount: Int = 0,
    @SerializedName("positive_count") val positiveCount: Int = 0,
    @SerializedName("neutral_count") val neutralCount: Int = 0,
    @SerializedName("negative_count") val negativeCount: Int = 0,
    @SerializedName("avg_rating") val avgRating: Double? = null,
    @SerializedName("safety_score") val safetyScore: Int? = null,
    @SerializedName("topics") val topics: List<String> = emptyList()
)

data class FeedbackSubmitResponseDto(
    @SerializedName("review_id") val reviewId: Int = 0,
    @SerializedName("sentiment") val sentiment: String = "neutral",
    @SerializedName("topics") val topics: List<String> = emptyList(),
    @SerializedName("trust_summary") val trustSummary: RiderTrustSummaryDto? = null
)

// 2. Best-Time-to-Ride Prediction DTOs

data class BestTimeForecastDayDto(
    @SerializedName("date") val date: String = "",
    @SerializedName("temp_min_c") val tempMinC: Double = 0.0,
    @SerializedName("temp_max_c") val tempMaxC: Double = 0.0,
    @SerializedName("rain_probability_pct") val rainProbabilityPct: Int = 0,
    @SerializedName("wind_max_kmh") val windMaxKmh: Double = 0.0,
    @SerializedName("condition") val condition: String = ""
)

data class BestTimePredictionDto(
    @SerializedName("destination") val destination: String = "",
    @SerializedName("starting_location") val startingLocation: String? = null,
    @SerializedName("travel_date") val travelDate: String? = null,
    @SerializedName("altitude_meters") val altitudeMeters: Int = 0,
    @SerializedName("difficulty") val difficulty: String = "Moderate",
    @SerializedName("estimated_riding_duration") val estimatedRidingDuration: String? = null,
    @SerializedName("recommended_departure_time") val recommendedDepartureTime: String? = null,
    @SerializedName("best_riding_window") val bestRidingWindow: String? = null,
    @SerializedName("recommended_travel_period") val recommendedTravelPeriod: String = "",
    @SerializedName("seasonal_pattern") val seasonalPattern: String = "",
    @SerializedName("crowd_prediction") val crowdPrediction: String = "",
    @SerializedName("historical_trips_analyzed") val historicalTripsAnalyzed: Int = 0,
    @SerializedName("live_forecast_available") val liveForecastAvailable: Boolean = false,
    @SerializedName("live_weather_summary") val liveWeatherSummary: String = "",
    @SerializedName("temp_min_c") val tempMinC: Double? = null,
    @SerializedName("temp_max_c") val tempMaxC: Double? = null,
    @SerializedName("rain_probability_pct") val rainProbabilityPct: Int? = null,
    @SerializedName("rain_and_wind_warnings") val rainAndWindWarnings: List<String> = emptyList(),
    @SerializedName("safety_recommendations") val safetyRecommendations: List<String> = emptyList(),
    @SerializedName("forecast_7_days") val forecast7Days: List<BestTimeForecastDayDto> = emptyList(),
    @SerializedName("explanation") val explanation: List<String> = emptyList()
)

// 3. Trip Cost Prediction & Expense Anomaly DTOs

data class ExpenseAnomalyDto(
    @SerializedName("expense_id") val expenseId: Int = 0,
    @SerializedName("title") val title: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("amount") val amount: Double = 0.0,
    @SerializedName("expected_max") val expectedMax: Double = 0.0,
    @SerializedName("paid_by_name") val paidByName: String = "",
    @SerializedName("expense_date") val expenseDate: String = "",
    @SerializedName("severity") val severity: String = "MODERATE",
    @SerializedName("explanation") val explanation: String = ""
)

data class TripCostPredictionDto(
    @SerializedName("distance_km") val distanceKm: Double = 0.0,
    @SerializedName("motorcycle_cc") val motorcycleCc: Int = 350,
    @SerializedName("estimated_mileage_kmpl") val estimatedMileageKmpl: Double = 29.0,
    @SerializedName("fuel_liters_required") val fuelLitersRequired: Double? = null,
    @SerializedName("rider_count") val riderCount: Int = 2,
    @SerializedName("estimated_days") val estimatedDays: Int = 1,
    @SerializedName("fuel_cost") val fuelCost: Double = 0.0,
    @SerializedName("toll_cost") val tollCost: Double = 0.0,
    @SerializedName("food_cost") val foodCost: Double = 0.0,
    @SerializedName("accommodation_cost") val accommodationCost: Double = 0.0,
    @SerializedName("other_cost") val otherCost: Double = 0.0,
    @SerializedName("total_estimated_cost") val totalEstimatedCost: Double = 0.0,
    @SerializedName("per_day_cost") val perDayCost: Double = 0.0,
    @SerializedName("cost_per_rider") val costPerRider: Double = 0.0,
    @SerializedName("model_mode") val modelMode: String = "regression_rule_fallback",
    @SerializedName("historical_expense_samples") val historicalExpenseSamples: Int = 0,
    @SerializedName("category_expected_ceilings") val categoryExpectedCeilings: Map<String, Double> = emptyMap(),
    @SerializedName("anomalies") val anomalies: List<ExpenseAnomalyDto> = emptyList()
)

// 4. Riding Behaviour Score DTOs

data class SpeedSampleDto(
    @SerializedName("t") val timeLabel: String = "",
    @SerializedName("speed") val speedKmh: Double = 0.0
)

data class RidingBehaviourHistoryItemDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("trip_id") val tripId: Int? = null,
    @SerializedName("ride_title") val rideTitle: String = "Recorded Ride",
    @SerializedName("overall_score") val overallScore: Int = 0,
    @SerializedName("smoothness_score") val smoothnessScore: Int = 0,
    @SerializedName("speed_discipline_score") val speedDisciplineScore: Int = 0,
    @SerializedName("acceleration_score") val accelerationScore: Int = 0,
    @SerializedName("braking_score") val brakingScore: Int = 0,
    @SerializedName("gps_samples_used") val gpsSamplesUsed: Int = 0,
    @SerializedName("distance_km") val distanceKm: Double = 0.0,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("avg_speed_kmh") val avgSpeedKmh: Double = 0.0,
    @SerializedName("max_speed_kmh") val maxSpeedKmh: Double = 0.0,
    @SerializedName("harsh_accel_events") val harshAccelEvents: Int = 0,
    @SerializedName("harsh_brake_events") val harshBrakeEvents: Int = 0,
    @SerializedName("overspeed_events") val overspeedEvents: Int = 0,
    @SerializedName("speed_series") val speedSeries: List<SpeedSampleDto> = emptyList(),
    @SerializedName("insights") val insights: List<String> = emptyList(),
    @SerializedName("notes") val notes: String = "",
    @SerializedName("computed_at") val computedAt: String = ""
)

data class RidingBehaviourScoreDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("trip_id") val tripId: Int? = null,
    @SerializedName("ride_title") val rideTitle: String? = null,
    @SerializedName("reliable_data") val reliableData: Boolean = false,
    @SerializedName("gps_samples_used") val gpsSamplesUsed: Int = 0,
    @SerializedName("overall_score") val overallScore: Int? = null,
    @SerializedName("smoothness_score") val smoothnessScore: Int? = null,
    @SerializedName("speed_discipline_score") val speedDisciplineScore: Int? = null,
    @SerializedName("acceleration_score") val accelerationScore: Int? = null,
    @SerializedName("braking_score") val brakingScore: Int? = null,
    @SerializedName("smoothness_label") val smoothnessLabel: String = "Insufficient Data",
    @SerializedName("speed_discipline_label") val speedDisciplineLabel: String = "Insufficient Data",
    @SerializedName("acceleration_control_label") val accelerationControlLabel: String = "Insufficient Data",
    @SerializedName("braking_behaviour_label") val brakingBehaviourLabel: String = "Insufficient Data",
    @SerializedName("distance_km") val distanceKm: Double = 0.0,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("avg_speed_kmh") val avgSpeedKmh: Double = 0.0,
    @SerializedName("max_speed_kmh") val maxSpeedKmh: Double = 0.0,
    @SerializedName("harsh_accel_events") val harshAccelEvents: Int = 0,
    @SerializedName("harsh_brake_events") val harshBrakeEvents: Int = 0,
    @SerializedName("overspeed_events") val overspeedEvents: Int = 0,
    @SerializedName("speed_series") val speedSeries: List<SpeedSampleDto> = emptyList(),
    @SerializedName("insights") val insights: List<String> = emptyList(),
    @SerializedName("notes") val notes: String = "",
    @SerializedName("history") val history: List<RidingBehaviourHistoryItemDto> = emptyList(),
    @SerializedName("trend_delta") val trendDelta: Int = 0
)

// 5. Auto Team Builder DTOs

data class AutoTeamMemberDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("city") val city: String = "",
    @SerializedName("motorcycle") val motorcycle: String = "",
    @SerializedName("motorcycle_cc") val motorcycleCc: Int = 350,
    @SerializedName("experience") val experience: String = "Intermediate",
    @SerializedName("budget") val budget: Int = 5000,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("similarity") val similarity: Double = 0.0
)

data class AutoRecommendedTeamDto(
    @SerializedName("team_name") val teamName: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("starting_city") val startingCity: String = "",
    @SerializedName("travel_dates") val travelDates: String = "",
    @SerializedName("budget") val budget: Int = 5000,
    @SerializedName("total_riders") val totalRiders: Int = 1,
    @SerializedName("max_capacity") val maxCapacity: Int = 5,
    @SerializedName("compatibility_percentage") val compatibilityPercentage: Int = 75,
    @SerializedName("reasons") val reasons: List<String> = emptyList(),
    @SerializedName("members") val members: List<AutoTeamMemberDto> = emptyList()
)

data class AutoTeamBuilderResponseDto(
    @SerializedName("recommended_teams") val recommendedTeams: List<AutoRecommendedTeamDto> = emptyList(),
    @SerializedName("message") val message: String = ""
)

data class RiderPreferencesDto(
    @SerializedName("punctuality_pref") val punctualityPref: String? = null,
    @SerializedName("speed_comfort") val speedComfort: String? = null,
    @SerializedName("communication_pref") val communicationPref: String? = null,
    @SerializedName("riding_styles") val ridingStyles: String? = null,
    @SerializedName("preferred_departure_time") val preferredDepartureTime: String? = null,
    @SerializedName("break_frequency") val breakFrequency: String? = null,
    @SerializedName("daily_distance_km") val dailyDistanceKm: Int? = null
)

data class SafetyAdvisorResponseDto(
    @SerializedName("destination") val destination: String = "",
    @SerializedName("starting_location") val startingLocation: String? = null,
    @SerializedName("concern_level") val concernLevel: String = "Moderate Concern",
    @SerializedName("concern_reason") val concernReason: String = "",
    @SerializedName("route_safety_summary") val routeSafetySummary: String = "",
    @SerializedName("weather_summary") val weatherSummary: String = "",
    @SerializedName("distance_km") val distanceKm: Double? = null,
    @SerializedName("duration_formatted") val durationFormatted: String? = null,
    @SerializedName("altitude_meters") val altitudeMeters: Int = 0,
    @SerializedName("weather_warnings") val weatherWarnings: List<String> = emptyList(),
    @SerializedName("mountain_precautions") val mountainPrecautions: List<String> = emptyList(),
    @SerializedName("highway_recommendations") val highwayRecommendations: List<String> = emptyList(),
    @SerializedName("protective_equipment") val protectiveEquipment: List<String> = emptyList(),
    @SerializedName("break_intervals") val breakIntervals: String = "",
    @SerializedName("emergency_preparation") val emergencyPreparation: List<String> = emptyList(),
    @SerializedName("disclaimer") val disclaimer: String = ""
)

data class RouteWeatherSectionDto(
    @SerializedName("section") val section: String = "",
    @SerializedName("condition") val condition: String = "",
    @SerializedName("temperature_c") val temperatureC: Double? = null,
    @SerializedName("rain_probability_pct") val rainProbabilityPct: Int? = null,
    @SerializedName("wind_speed_kmh") val windSpeedKmh: Double? = null
)

data class WeatherAwarePlanningResponseDto(
    @SerializedName("starting_location") val startingLocation: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("distance_km") val distanceKm: Double = 0.0,
    @SerializedName("duration_formatted") val durationFormatted: String = "",
    @SerializedName("weather_risk") val weatherRisk: String = "",
    @SerializedName("postpone_recommended") val postponeRecommended: Boolean = false,
    @SerializedName("departure_advice") val departureAdvice: String = "",
    @SerializedName("route_weather_sections") val routeWeatherSections: List<RouteWeatherSectionDto> = emptyList(),
    @SerializedName("rider_reliability") val riderReliability: String = ""
)

data class SmartRestStopSuggestionDto(
    @SerializedName("place_name") val placeName: String = "",
    @SerializedName("place_type") val placeType: String = "",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("distance_from_route") val distanceFromRoute: String = "",
    @SerializedName("detour_km") val detourKm: Double? = null,
    @SerializedName("estimated_arrival") val estimatedArrival: String = "",
    @SerializedName("reason") val reason: String = ""
)

data class SynchronizedRestStopDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("trip_id") val tripId: Int = 0,
    @SerializedName("place_name") val placeName: String = "",
    @SerializedName("place_type") val placeType: String = "",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("distance_from_route") val distanceFromRoute: String? = null,
    @SerializedName("status") val status: String = "suggested",
    @SerializedName("selected_by_name") val selectedByName: String? = null
)

data class SmartRestStopsResponseDto(
    @SerializedName("trip_id") val tripId: Int? = null,
    @SerializedName("starting_location") val startingLocation: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("distance_km") val distanceKm: Double? = null,
    @SerializedName("duration_formatted") val durationFormatted: String? = null,
    @SerializedName("suggestions") val suggestions: List<SmartRestStopSuggestionDto> = emptyList(),
    @SerializedName("synchronized_stops") val synchronizedStops: List<SynchronizedRestStopDto> = emptyList()
)

// 6. Trust Score, Spam Moderation & Sentiment DTOs

data class RiderTrustProfileDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("trust_score") val trustScore: Int = 65,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("verification_status") val verificationStatus: String = "unverified",
    @SerializedName("face_similarity_score") val faceSimilarityScore: Double? = null,
    @SerializedName("sentiment_tags") val sentimentTags: List<String> = emptyList(),
    @SerializedName("signals") val signals: List<String> = emptyList(),
    @SerializedName("review_count") val reviewCount: Int = 0,
    @SerializedName("reported_count") val reportedCount: Int = 0
)

data class FlaggedProfileDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("email") val email: String = "",
    @SerializedName("flag_reason") val flagReason: String = "",
    @SerializedName("risk_score") val riskScore: Int = 0,
    @SerializedName("status") val status: String = "pending",
    @SerializedName("created_at") val createdAt: String = ""
)

data class FlaggedReviewDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("reviewer_id") val reviewerId: Int = 0,
    @SerializedName("reviewed_user_id") val reviewedUserId: Int = 0,
    @SerializedName("rating") val rating: Double = 0.0,
    @SerializedName("review_text") val reviewText: String = "",
    @SerializedName("is_flagged_spam") val isFlaggedSpam: Int = 0,
    @SerializedName("spam_reason") val spamReason: String? = null,
    @SerializedName("reviewer_name") val reviewerName: String = "",
    @SerializedName("reviewed_name") val reviewedName: String = ""
)

data class ModerationDashboardDto(
    @SerializedName("flagged_profiles") val flaggedProfiles: List<FlaggedProfileDto> = emptyList(),
    @SerializedName("flagged_reviews") val flaggedReviews: List<FlaggedReviewDto> = emptyList(),
    @SerializedName("is_admin") val isAdmin: Boolean = false
)

// 7. Meeting Point Lateness Prediction DTOs

data class MeetingPointMetaDto(
    @SerializedName("label") val label: String = "",
    @SerializedName("lat") val lat: Double = 0.0,
    @SerializedName("lng") val lng: Double = 0.0,
    @SerializedName("status") val status: String = "pending"
)

data class RiderArrivalPredictionDto(
    @SerializedName("rider_id") val riderId: Int = 0,
    @SerializedName("rider_name") val riderName: String = "",
    @SerializedName("has_gps") val hasGps: Boolean = false,
    @SerializedName("distance_remaining_km") val distanceRemainingKm: Double? = null,
    @SerializedName("predicted_speed_kmh") val predictedSpeedKmh: Double? = null,
    @SerializedName("eta_minutes") val etaMinutes: Int? = null,
    @SerializedName("expected_arrival_time") val expectedArrivalTime: String = "",
    @SerializedName("delay_minutes") val delayMinutes: Int = 0,
    @SerializedName("is_likely_late") val isLikelyLate: Boolean = false,
    @SerializedName("off_route_warning") val offRouteWarning: Boolean = false,
    @SerializedName("last_seen_seconds") val lastSeenSeconds: Int? = null,
    @SerializedName("status") val status: String = ""
)

data class MeetingPointPredictionResponseDto(
    @SerializedName("unauthorized") val unauthorized: Boolean = false,
    @SerializedName("trip_id") val tripId: Int = 0,
    @SerializedName("team_name") val teamName: String = "",
    @SerializedName("has_meeting_point") val hasMeetingPoint: Boolean = false,
    @SerializedName("meeting_point") val meetingPoint: MeetingPointMetaDto? = null,
    @SerializedName("group_split_warning") val groupSplitWarning: Boolean = false,
    @SerializedName("predictions") val predictions: List<RiderArrivalPredictionDto> = emptyList(),
    @SerializedName("message") val message: String? = null
)

// --- NEW 7 AI INTELLIGENCE MODULES ---

data class FuelCalculatorResponseDto(
    @SerializedName("start_location") val startLocation: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("distance_km") val distanceKm: Double = 0.0,
    @SerializedName("distance_source") val distanceSource: String = "osrm_route",
    @SerializedName("motorcycle_model") val motorcycleModel: String = "",
    @SerializedName("mileage_km_per_l") val mileageKmPerL: Double = 0.0,
    @SerializedName("petrol_price") val petrolPrice: Double = 0.0,
    @SerializedName("riders") val riders: Int = 1,
    @SerializedName("fuel_required_litres") val fuelRequiredLitres: Double = 0.0,
    @SerializedName("per_rider_fuel_cost") val perRiderFuelCost: Double = 0.0,
    @SerializedName("group_fuel_litres") val groupFuelLitres: Double = 0.0,
    @SerializedName("group_total_fuel_cost") val groupTotalFuelCost: Double = 0.0,
    @SerializedName("estimated_fuel_stops") val estimatedFuelStops: Int = 0,
    @SerializedName("explanation") val explanation: String = ""
)

data class PreRideChecklistItemDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("label") val label: String = "",
    @SerializedName("important") val important: Boolean = false,
    @SerializedName("checked") val checked: Boolean = false
)

data class PreRideChecklistResponseDto(
    @SerializedName("items") val items: List<PreRideChecklistItemDto> = emptyList(),
    @SerializedName("completed_count") val completedCount: Int = 0,
    @SerializedName("total_count") val totalCount: Int = 0,
    @SerializedName("completion_percentage") val completionPercentage: Int = 0,
    @SerializedName("incomplete_important_items") val incompleteImportantItems: List<String> = emptyList(),
    @SerializedName("readiness_summary") val readinessSummary: String = "",
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class WeatherAdvisorDepartureWindowDto(
    @SerializedName("window") val window: String = "",
    @SerializedName("temp_c") val tempC: Double = 0.0,
    @SerializedName("rain_probability") val rainProbability: Int = 0,
    @SerializedName("wind_kmh") val windKmh: Double = 0.0,
    @SerializedName("recommended") val recommended: Boolean = false
)

data class WeatherAdvisorResponseDto(
    @SerializedName("forecast_available") val forecastAvailable: Boolean = false,
    @SerializedName("start_location") val startLocation: String = "",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("travel_date") val travelDate: String = "",
    @SerializedName("departure_time") val departureTime: String = "",
    @SerializedName("temp_min_c") val tempMinC: Double = 0.0,
    @SerializedName("temp_max_c") val tempMaxC: Double = 0.0,
    @SerializedName("rain_probability_max") val rainProbabilityMax: Int = 0,
    @SerializedName("wind_speed_max_kmh") val windSpeedMaxKmh: Double = 0.0,
    @SerializedName("weather_condition") val weatherCondition: String = "",
    @SerializedName("travel_suitability") val travelSuitability: String = "",
    @SerializedName("risk_level") val riskLevel: String = "Unknown",
    @SerializedName("summary") val summary: String = "",
    @SerializedName("alternative_suggestion") val alternativeSuggestion: String = "",
    @SerializedName("historical_guidance") val historicalGuidance: String = "",
    @SerializedName("precautions") val precautions: List<String> = emptyList(),
    @SerializedName("departure_windows") val departureWindows: List<WeatherAdvisorDepartureWindowDto> = emptyList()
)

data class BestSeasonMonthDto(
    @SerializedName("month") val month: String = "",
    @SerializedName("rating") val rating: String = "",
    @SerializedName("explanation") val explanation: String = ""
)

data class BestSeasonResponseDto(
    @SerializedName("destination") val destination: String = "",
    @SerializedName("start_location") val startLocation: String = "",
    @SerializedName("preferred_month") val preferredMonth: String = "",
    @SerializedName("duration_days") val durationDays: Int = 3,
    @SerializedName("recommended_window") val recommendedWindow: String = "",
    @SerializedName("less_suitable_months") val lessSuitableMonths: String = "",
    @SerializedName("temperature_pattern") val temperaturePattern: String = "",
    @SerializedName("rainfall_pattern") val rainfallPattern: String = "",
    @SerializedName("altitude_meters") val altitudeMeters: Int = 0,
    @SerializedName("is_high_altitude") val isHighAltitude: Boolean = false,
    @SerializedName("historical_summary") val historicalSummary: String = "",
    @SerializedName("monsoon_and_terrain_notes") val monsoonAndTerrainNotes: String = "",
    @SerializedName("month_comparison") val monthComparison: List<BestSeasonMonthDto> = emptyList(),
    @SerializedName("disclaimer") val disclaimer: String = ""
)

data class GearRecommendationItemDto(
    @SerializedName("item") val item: String = "",
    @SerializedName("category") val category: String = "",
    @SerializedName("group") val group: String = "Essential Gear",
    @SerializedName("reason") val reason: String = ""
)

data class GearAdvisorResponseDto(
    @SerializedName("destination") val destination: String = "",
    @SerializedName("travel_month") val travelMonth: String = "",
    @SerializedName("duration_days") val durationDays: Int = 3,
    @SerializedName("terrain") val terrain: String = "",
    @SerializedName("expected_weather") val expectedWeather: String = "",
    @SerializedName("riding_experience") val ridingExperience: String = "",
    @SerializedName("recommended_gear") val recommendedGear: List<GearRecommendationItemDto> = emptyList(),
    @SerializedName("safety_disclaimer") val safetyDisclaimer: String = ""
)

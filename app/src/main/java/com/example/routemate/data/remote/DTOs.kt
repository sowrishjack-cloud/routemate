package com.example.routemate.data.remote

import com.google.gson.annotations.SerializedName

// Generic API Response Wrapper
data class ApiResponse<T>(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String? = null,
    @SerializedName("data") val data: T? = null,
    @SerializedName("errors") val errors: Map<String, List<String>>? = null
) {
    val isSuccess: Boolean get() = status == "success"
}

// Authentication DTOs
data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone_number") val phoneNumber: String? = null,
    @SerializedName("city_state") val cityState: String? = null,
    @SerializedName("firebase_id_token") val firebaseIdToken: String
)

data class AuthData(
    @SerializedName("token") val token: String,
    @SerializedName("user") val user: UserDto
)

data class CheckEmailRequest(
    @SerializedName("email") val email: String
)

data class CheckEmailResponseDto(
    @SerializedName("available") val available: Boolean = true,
    @SerializedName("exists") val exists: Boolean = false,
    @SerializedName("email_verified") val emailVerified: Boolean = false,
    @SerializedName("message") val message: String? = null
)

data class RegisterResponseDto(
    @SerializedName("requires_otp_verification") val requiresOtpVerification: Boolean = true,
    @SerializedName("email_verified") val emailVerified: Boolean = false,
    @SerializedName("email") val email: String = "",
    @SerializedName("expires_in_seconds") val expiresInSeconds: Int = 300,
    @SerializedName("resend_cooldown_seconds") val resendCooldownSeconds: Int = 45
)

data class SendOtpRequest(
    @SerializedName("email") val email: String
)

data class SendOtpResponseDto(
    @SerializedName("email") val email: String = "",
    @SerializedName("expires_in_seconds") val expiresInSeconds: Int = 300,
    @SerializedName("resend_cooldown_seconds") val resendCooldownSeconds: Int = 45
)

data class VerifyOtpRequest(
    @SerializedName("email") val email: String,
    @SerializedName("otp") val otp: String
)

data class UserDto(
    @SerializedName("id") val id: Int,
    @SerializedName("email") val email: String,
    @SerializedName("full_name") val fullName: String,
    @SerializedName("phone_number") val phoneNumber: String? = null,
    @SerializedName("age") val age: Int? = null,
    @SerializedName("city_state") val cityState: String? = null,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("theme_preference") val themePreference: String? = "system",
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("email_verified") val emailVerified: Boolean = false,
    @SerializedName("account_status") val accountStatus: String = "active",
    @SerializedName("role") val role: String = "user",
    @SerializedName("profile_completed") val profileCompleted: Boolean = false
)

// Rider DTO
data class RiderDto(
    @SerializedName("id") val id: String? = "1",
    @SerializedName("name") val name: String? = "Rider",
    @SerializedName("destination") val destination: String? = "Scenic Route",
    @SerializedName("dates") val dates: String? = "Upcoming",
    @SerializedName("level") val level: String? = "Moderate",
    @SerializedName("budget") val budget: Int? = 2000,
    @SerializedName("description") val description: String? = "",
    @SerializedName("startingPoint") val startingPoint: String? = "Chennai",
    @SerializedName("distance") val distance: String? = "150 km",
    @SerializedName("duration") val duration: String? = "3 hrs",
    @SerializedName("meetingPoint") val meetingPoint: String? = "Starting Point",
    @SerializedName("riderCount") val riderCount: String? = "1 rider",
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("avatar_url") val avatarUrlSnake: String? = null,
    @SerializedName("cityState") val cityState: String? = null,
    @SerializedName("motorcycleBrand") val motorcycleBrand: String? = null,
    @SerializedName("motorcycleModel") val motorcycleModel: String? = null,
    @SerializedName("motorcycleBrandModel") val motorcycleBrandModel: String? = null,
    @SerializedName("motorcycleCc") val motorcycleCc: Int? = null,
    @SerializedName("ridingStyles") val ridingStyles: List<String>? = null,
    @SerializedName("yearsExperience") val yearsExperience: Int? = null,
    @SerializedName("compatibilityScore") val compatibilityScore: Int? = null,
    @SerializedName("compatibilityLabel") val compatibilityLabel: String? = null,
    @SerializedName("isVerified") val isVerified: Boolean = false,
    @SerializedName("trustScore") val trustScore: Int? = null,
    @SerializedName("trustTags") val trustTags: List<String>? = null,
    @SerializedName("status") val status: String? = "open",
    @SerializedName("teamId") val teamId: Int? = null
) {
    val safeId: String get() = id ?: "1"
    val safeName: String get() = if (name.isNullOrBlank()) "Rider" else name
    val safeDestination: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(destination, "Scenic Route")
    val safeDates: String get() = if (dates.isNullOrBlank()) "Upcoming" else dates
    val safeLevel: String get() = if (level.isNullOrBlank()) "Moderate" else level
    val safeBudget: Int get() = budget ?: 2000
    val safeDescription: String get() = description ?: ""
    val safeStartingPoint: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(startingPoint, "Starting location unavailable")
    val safeDistance: String get() = if (distance.isNullOrBlank()) "150 km" else distance
    val safeDuration: String get() = if (duration.isNullOrBlank()) "3 hrs" else duration
    val safeMeetingPoint: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(meetingPoint, "Meeting Point To Be Decided")
    val safeRiderCount: String get() = if (riderCount.isNullOrBlank()) "1 rider" else riderCount
}

// Team DTO
data class TeamJoinedMemberDto(
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("full_name") val fullName: String = "",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false
)

data class TeamDto(
    @SerializedName("id") val id: String? = "1",
    @SerializedName("name") val name: String? = "Riding Crew",
    @SerializedName("destination") val destination: String? = "Scenic Route",
    @SerializedName("dates") val dates: String? = "Upcoming",
    @SerializedName("route") val route: String? = "Scenic Highway",
    @SerializedName("budget") val budget: Int? = 2500,
    @SerializedName("members") val members: Int? = 1,
    @SerializedName("target") val target: Int? = 6,
    @SerializedName("level") val level: String? = "All levels",
    @SerializedName("description") val description: String? = "",
    @SerializedName("startingPoint") val startingPoint: String? = null,
    @SerializedName("distance") val distance: String? = null,
    @SerializedName("duration") val duration: String? = null,
    @SerializedName("meetingPoint") val meetingPoint: String? = null,
    @SerializedName("status") val status: String? = "open",
    @SerializedName("leader_id") val leaderId: Int? = null,
    @SerializedName("leaderName") val leaderName: String? = null,
    @SerializedName("leaderAvatar") val leaderAvatar: String? = null,
    @SerializedName("availableSeats") val availableSeats: Int? = null,
    @SerializedName("leaderIsVerified") val leaderIsVerified: Boolean = false,
    @SerializedName("isMember") val isMember: Boolean = false,
    @SerializedName("isRequested") val isRequested: Boolean = false,
    @SerializedName("membershipStatus") val membershipStatus: String? = "none",
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("joined_members") val joinedMembers: List<TeamJoinedMemberDto> = emptyList()
) {
    val safeId: String get() = id ?: "1"
    val safeName: String get() = if (name.isNullOrBlank()) "Riding Crew" else name
    val safeDestination: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(destination, "Scenic Route")
    val safeDates: String get() = if (dates.isNullOrBlank()) "Upcoming" else dates
    val safeRoute: String get() = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(startingPoint, destination, route)
    val safeBudget: Int get() = budget ?: 2500
    val safeMembers: Int get() = members ?: 1
    val safeTarget: Int get() = target ?: 6
    val safeLevel: String get() = if (level.isNullOrBlank()) "All levels" else level
    val safeDescription: String get() = description ?: ""
    val safeStartingPoint: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(startingPoint, "Starting location unavailable")
    val safeDistance: String get() = if (distance.isNullOrBlank()) "150 km" else distance
    val safeDuration: String get() = if (duration.isNullOrBlank()) "3 hrs" else duration
    val safeMeetingPoint: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(meetingPoint, "Meeting Point To Be Decided")
}

// Home Feed DTOs
data class HomeFeedDto(
    @SerializedName("destinations") val destinations: List<DestinationDto> = emptyList(),
    @SerializedName("recommended_rides") val recommendedRides: List<RecommendedRideDto> = emptyList(),
    @SerializedName("nearby_riders") val nearbyRiders: List<NearbyRiderDto> = emptyList()
)

data class DestinationDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = "Destination",
    @SerializedName("subtitle") val subtitle: String? = null,
    @SerializedName("description") val description: String? = "",
    @SerializedName("imageRes") val imageRes: String? = "",
    @SerializedName("state") val state: String? = "",
    @SerializedName("region") val region: String? = "India",
    @SerializedName("category") val category: String? = "Mountain & Hill",
    @SerializedName("latitude") val latitude: Double? = 0.0,
    @SerializedName("longitude") val longitude: Double? = 0.0,
    @SerializedName("altitudeMeters") val altitudeMeters: Int? = 0,
    @SerializedName("difficulty") val difficulty: String? = "Moderate",
    @SerializedName("recommendedSeasons") val recommendedSeasons: String? = "All Year",
    @SerializedName("bestMonths") val bestMonths: String? = "Jan-Dec",
    @SerializedName("roadAccessibility") val roadAccessibility: String? = null,
    @SerializedName("permitRequired") val permitRequired: String? = "None",
    @SerializedName("hasAmsWarning") val hasAmsWarning: Boolean = false,
    @SerializedName("acclimatizationWarning") val acclimatizationWarning: String? = null,
    @SerializedName("weatherAdvisory") val weatherAdvisory: String? = null,
    @SerializedName("estimatedBudgetMin") val estimatedBudgetMin: Int? = 3000,
    @SerializedName("estimatedBudgetMax") val estimatedBudgetMax: Int? = 12000,
    @SerializedName("popularityScore") val popularityScore: Int? = 85,
    @SerializedName("imageTag") val imageTag: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("isFeatured") val isFeatured: Boolean = false,
    @SerializedName("isFavorite") val isFavorite: Boolean = false,
    @SerializedName("source") val source: String? = null,
    @SerializedName("isCurated") val isCurated: Boolean = true
) {
    val safeName: String get() = if (name.isNullOrBlank()) "Destination" else name
    val safeSubtitle: String get() = subtitle ?: ""
    val safeDescription: String get() = description ?: ""
    val safeImageRes: String get() = imageRes ?: ""
    val safeState: String get() = state ?: ""
    val safeRegion: String get() = if (region.isNullOrBlank()) "India" else region
    val safeCategory: String get() = if (category.isNullOrBlank()) "Mountain & Hill" else category
    val safeAltitude: Int get() = altitudeMeters ?: 0
    val safeDifficulty: String get() = if (difficulty.isNullOrBlank()) "Moderate" else difficulty
    val safePermit: String get() = if (permitRequired.isNullOrBlank()) "None" else permitRequired
    val isHighAltitude: Boolean get() = safeAltitude >= 3000 || hasAmsWarning
    val safeBudgetMin: Int get() = estimatedBudgetMin ?: 3000
    val safeBudgetMax: Int get() = estimatedBudgetMax ?: 12000
}

data class DestinationListData(
    @SerializedName("total") val total: Int = 0,
    @SerializedName("limit") val limit: Int = 100,
    @SerializedName("offset") val offset: Int = 0,
    @SerializedName("count") val count: Int = 0,
    @SerializedName("destinations") val destinations: List<DestinationDto> = emptyList()
)

data class AmsGuidelinesDto(
    @SerializedName("isHighAltitude") val isHighAltitude: Boolean = false,
    @SerializedName("altitudeMeters") val altitudeMeters: Int = 0,
    @SerializedName("riskLevel") val riskLevel: String = "Low",
    @SerializedName("acclimatizationProtocol") val acclimatizationProtocol: String = "",
    @SerializedName("hydration") val hydration: String = "",
    @SerializedName("symptomWarning") val symptomWarning: String = "",
    @SerializedName("emergencyMedication") val emergencyMedication: String = ""
)

data class DestinationDetailData(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = "Destination",
    @SerializedName("subtitle") val subtitle: String? = null,
    @SerializedName("description") val description: String? = "",
    @SerializedName("state") val state: String? = "",
    @SerializedName("region") val region: String? = "India",
    @SerializedName("category") val category: String? = "Mountain & Hill",
    @SerializedName("latitude") val latitude: Double? = 0.0,
    @SerializedName("longitude") val longitude: Double? = 0.0,
    @SerializedName("altitudeMeters") val altitudeMeters: Int? = 0,
    @SerializedName("difficulty") val difficulty: String? = "Moderate",
    @SerializedName("recommendedSeasons") val recommendedSeasons: String? = "All Year",
    @SerializedName("bestMonths") val bestMonths: String? = "Jan-Dec",
    @SerializedName("roadAccessibility") val roadAccessibility: String? = null,
    @SerializedName("permitRequired") val permitRequired: String? = "None",
    @SerializedName("hasAmsWarning") val hasAmsWarning: Boolean = false,
    @SerializedName("acclimatizationWarning") val acclimatizationWarning: String? = null,
    @SerializedName("weatherAdvisory") val weatherAdvisory: String? = null,
    @SerializedName("estimatedBudgetMin") val estimatedBudgetMin: Int? = 3000,
    @SerializedName("estimatedBudgetMax") val estimatedBudgetMax: Int? = 12000,
    @SerializedName("popularityScore") val popularityScore: Int? = 85,
    @SerializedName("imageTag") val imageTag: String? = null,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("isFeatured") val isFeatured: Boolean = false,
    @SerializedName("isFavorite") val isFavorite: Boolean = false,
    @SerializedName("amsGuidelines") val amsGuidelines: AmsGuidelinesDto? = null,
    @SerializedName("motorcycleReadiness") val motorcycleReadiness: List<String> = emptyList(),
    @SerializedName("nearbyDestinations") val nearbyDestinations: List<DestinationDto> = emptyList()
)

data class SeasonalDestinationsData(
    @SerializedName("month") val month: String = "",
    @SerializedName("seasonTitle") val seasonTitle: String = "",
    @SerializedName("seasonSummary") val seasonSummary: String = "",
    @SerializedName("ridingAdvice") val ridingAdvice: String = "",
    @SerializedName("recommendedRegions") val recommendedRegions: List<String> = emptyList(),
    @SerializedName("avoidRegions") val avoidRegions: List<String> = emptyList(),
    @SerializedName("destinationsCount") val destinationsCount: Int = 0,
    @SerializedName("destinations") val destinations: List<DestinationDto> = emptyList()
)

data class RegionCountDto(
    @SerializedName("region") val region: String = "",
    @SerializedName("count") val count: Int = 0,
    @SerializedName("max_altitude") val maxAltitude: Int? = 0
)

data class CategoryCountDto(
    @SerializedName("category") val category: String = "",
    @SerializedName("count") val count: Int = 0
)

data class DifficultyCountDto(
    @SerializedName("difficulty") val difficulty: String = "",
    @SerializedName("count") val count: Int = 0
)

data class DestinationCategoriesData(
    @SerializedName("totalDestinations") val totalDestinations: Int = 0,
    @SerializedName("highAltitudeDestinations") val highAltitudeDestinations: Int = 0,
    @SerializedName("regions") val regions: List<RegionCountDto> = emptyList(),
    @SerializedName("categories") val categories: List<CategoryCountDto> = emptyList(),
    @SerializedName("difficulties") val difficulties: List<DifficultyCountDto> = emptyList()
)

data class ToggleFavoriteData(
    @SerializedName("destinationId") val destinationId: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("isFavorite") val isFavorite: Boolean = false
)

data class OnlineSearchResultsData(
    @SerializedName("query") val query: String = "",
    @SerializedName("total") val total: Int = 0,
    @SerializedName("results") val results: List<DestinationDto> = emptyList()
)

data class RecommendedRideDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("route") val route: String? = "Scenic Route",
    @SerializedName("date") val date: String? = "Upcoming",
    @SerializedName("distance") val distance: String? = "100 km",
    @SerializedName("budget") val budget: Int? = 1500,
    @SerializedName("riders") val riders: String? = "1 rider",
    @SerializedName("destination") val destination: String? = "Destination",
    @SerializedName("startingPoint") val startingPoint: String? = "Start",
    @SerializedName("duration") val duration: String? = "2 hrs",
    @SerializedName("meetingPoint") val meetingPoint: String? = "Meeting Point",
    @SerializedName("title") val title: String? = "Ride"
) {
    val safeRoute: String get() = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(startingPoint, destination, route)
    val safeDate: String get() = if (date.isNullOrBlank()) "Upcoming" else date
    val safeDistance: String get() = if (distance.isNullOrBlank()) "100 km" else distance
    val safeBudget: Int get() = budget ?: 1500
    val safeRiders: String get() = if (riders.isNullOrBlank()) "1 rider" else riders
    val safeDestination: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(destination, "Scenic Ride")
    val safeTitle: String get() = if (title.isNullOrBlank() || com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(title)) safeRoute else title
}

data class NearbyRiderDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = "Rider",
    @SerializedName("experience") val experience: String? = "Experienced",
    @SerializedName("destination") val destination: String? = "Destination",
    @SerializedName("avatarRes") val avatarRes: String? = "ic_avatar_1",
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("motorcycle_model") val motorcycleModel: String? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("connection_status") val connectionStatus: String? = "none",
    @SerializedName("is_verified") val isVerified: Boolean? = false,
    @SerializedName("tripId") val tripId: Int? = 0,
    @SerializedName("title") val title: String? = "Ride",
    @SerializedName("dates") val dates: String? = "Upcoming",
    @SerializedName("distance") val distance: String? = "100 km",
    @SerializedName("duration") val duration: String? = "2 hrs",
    @SerializedName("budget") val budget: Int? = 1500,
    @SerializedName("startingPoint") val startingPoint: String? = "Starting location unavailable",
    @SerializedName("meetingPoint") val meetingPoint: String? = "Meeting Point",
    @SerializedName("riderCount") val riderCount: String? = "1 rider"
) {
    val safeName: String get() = if (name.isNullOrBlank()) "Rider" else name
    val safeExperience: String get() = if (experience.isNullOrBlank()) "Experienced" else experience
    val safeDestination: String get() = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(destination, "Scenic Route")
    val safeDates: String get() = if (dates.isNullOrBlank()) "Upcoming" else dates
    val safeDistance: String get() = if (distance.isNullOrBlank()) "100 km" else distance
    val safeBudget: Int get() = budget ?: 1500
}

// Learning Resource DTO
data class LearningResourceDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("icon") val icon: String? = "🏍️",
    @SerializedName("title") val title: String? = "Rider Guide",
    @SerializedName("summary") val summary: String? = "",
    @SerializedName("category") val category: String? = "Safety",
    @SerializedName("display_order") val displayOrder: Int = 0,
    @SerializedName("reading_time") val readingTime: String? = "3 min read",
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("completed_at") val completedAt: String? = null
) {
    val safeReadingTime: String get() = if (readingTime.isNullOrBlank()) "3 min read" else readingTime
    val safeTitle: String get() = if (title.isNullOrBlank()) "Rider Guide" else title
    val safeIcon: String get() = if (icon.isNullOrBlank()) "🏍️" else icon
    val safeSummary: String get() = summary ?: ""
    val safeCategory: String get() = if (category.isNullOrBlank()) "Safety" else category
}

// Notification DTO
data class NotificationDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("actor_user_id") val actorUserId: Int? = null,
    @SerializedName("actor_name") val actorName: String? = null,
    @SerializedName("actor_avatar") val actorAvatar: String? = null,
    @SerializedName("title") val title: String? = "Notification",
    @SerializedName("message") val message: String? = "",
    @SerializedName("type") val type: String? = "system",
    @SerializedName("team_id") val teamId: Int? = null,
    @SerializedName("trip_id") val tripId: Int? = null,
    @SerializedName("request_id") val requestId: Int? = null,
    @SerializedName("action_route") val actionRoute: String? = null,
    @SerializedName("is_read") val isRead: Int = 0,
    @SerializedName("created_at") val createdAt: String? = ""
)

data class UnreadCountDto(
    @SerializedName("unread_count") val unreadCount: Int = 0
)

data class RegisterFcmTokenRequest(
    @SerializedName("fcm_token") val fcmToken: String,
    @SerializedName("device_id") val deviceId: String? = null,
    @SerializedName("platform") val platform: String = "android"
)

data class NotificationPreferencesDto(
    @SerializedName("new_team") val newTeam: Boolean = true,
    @SerializedName("team_updates") val teamUpdates: Boolean = true,
    @SerializedName("ride_requests") val rideRequests: Boolean = true,
    @SerializedName("partner_updates") val partnerUpdates: Boolean = true,
    @SerializedName("trip_events") val tripEvents: Boolean = true,
    @SerializedName("chat_messages") val chatMessages: Boolean = true,
    @SerializedName("weather_safety") val weatherSafety: Boolean = true,
    @SerializedName("marketing") val marketing: Boolean = false
)

// Profile DTO for GET and PUT
data class ProfileDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("phone_number") val phoneNumber: String? = null,
    @SerializedName("age") val age: Int? = null,
    @SerializedName("city_state") val cityState: String? = null,
    @SerializedName("bio") val bio: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("theme_preference") val themePreference: String? = "system",

    @SerializedName("riding_experience") val ridingExperience: String? = null,
    @SerializedName("years_experience") val yearsExperience: Int? = null,
    @SerializedName("motorcycle_brand") val motorcycleBrand: String? = null,
    @SerializedName("motorcycle_model") val motorcycleModel: String? = null,
    @SerializedName("motorcycle_brand_model") val motorcycleBrandModel: String? = null,
    @SerializedName("motorcycle_cc") val motorcycleCc: Int? = null,
    @SerializedName("motorcycle_registration_number") val motorcycleRegistrationNumber: String? = null,
    @SerializedName("riding_styles") val ridingStyles: String? = null,
    @SerializedName("typical_distance") val typicalDistance: String? = null,
    @SerializedName("preferred_destinations") val preferredDestinations: String? = null,
    @SerializedName("preferred_group_size") val preferredGroupSize: String? = null,
    @SerializedName("is_open_to_teams") val isOpenToTeams: Int? = 1,
    @SerializedName("is_willing_to_mentor") val isWillingToMentor: Int? = 0,

    @SerializedName("min_budget") val minBudget: Int? = null,
    @SerializedName("max_budget") val maxBudget: Int? = null,
    @SerializedName("preferred_duration") val preferredDuration: String? = null,
    @SerializedName("preferred_departure_time") val preferredDepartureTime: String? = null,
    @SerializedName("travel_pace") val travelPace: String? = null,
    @SerializedName("accommodation_preference") val accommodationPreference: String? = null,
    @SerializedName("starting_city") val startingCity: String? = null,

    @SerializedName("helmet_gear_confirmed") val helmetGearConfirmed: Int? = 1,
    @SerializedName("emergency_contact_name") val emergencyContactName: String? = null,
    @SerializedName("emergency_contact_phone") val emergencyContactPhone: String? = null,
    @SerializedName("preferred_language") val preferredLanguage: String? = null,
    @SerializedName("share_live_location") val shareLiveLocation: Int? = 1,
    @SerializedName("agree_safety_guidelines") val agreeSafetyGuidelines: Int? = 1,

    @SerializedName("riding_styles_list") val ridingStylesList: List<String>? = emptyList(),
    @SerializedName("preferred_destinations_list") val preferredDestinationsList: List<String>? = emptyList(),
    @SerializedName("profile_completed") val profileCompleted: Boolean = false,
    @SerializedName("completion_percentage") val completionPercentage: Int = 0,
    @SerializedName("missing_fields") val missingFields: List<String>? = emptyList()
)

// Join Response DTO
data class JoinResponseDto(
    @SerializedName("status") val status: String? = null,
    @SerializedName("already_requested") val alreadyRequested: Boolean? = null,
    @SerializedName("already_member") val alreadyMember: Boolean? = null,
    @SerializedName("team_id") val teamId: Int? = null,
    @SerializedName("current_members") val currentMembers: Int? = null,
    @SerializedName("target_members") val targetMembers: Int? = null
)

data class TeamMemberDto(
    @SerializedName("member_id") val memberId: Int = 0,
    @SerializedName("team_id") val teamId: Int = 0,
    @SerializedName("user_id") val userId: Int = 0,
    @SerializedName("role") val role: String? = "member",
    @SerializedName("status") val status: String? = "approved",
    @SerializedName("name") val name: String? = "Rider",
    @SerializedName("city_state") val cityState: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    @SerializedName("is_verified") val isVerified: Any? = null,
    @SerializedName("riding_experience") val ridingExperience: String? = null,
    @SerializedName("motorcycle_brand_model") val motorcycleBrandModel: String? = null
) {
    val verifiedFlag: Boolean
        get() = when (isVerified) {
            is Boolean -> isVerified
            is Number -> isVerified.toInt() == 1
            is String -> isVerified == "1" || isVerified.equals("true", ignoreCase = true)
            else -> false
        }
}

data class TeamMembersResponseDto(
    @SerializedName("team_id") val teamId: Int = 0,
    @SerializedName("team_name") val teamName: String? = null,
    @SerializedName("total_members") val totalMembers: Int = 0,
    @SerializedName("members") val members: List<TeamMemberDto> = emptyList()
)

data class TripStatusDto(
    @SerializedName("is_requested") val isRequested: Boolean = false,
    @SerializedName("status") val status: String? = null
)

// Profile Photo Upload DTOs
data class UploadPhotoRequest(
    @SerializedName("photo_base64") val photoBase64: String
)

data class UploadPhotoResponseDto(
    @SerializedName("url") val url: String,
    @SerializedName("relative_url") val relativeUrl: String
)

// Create Trip DTOs
data class CreateTripRequest(
    @SerializedName("title") val title: String,
    @SerializedName("destination") val destination: String,
    @SerializedName("starting_point") val startingPoint: String,
    @SerializedName("dates") val dates: String,
    @SerializedName("distance") val distance: String = "150 km",
    @SerializedName("duration") val duration: String = "1 day",
    @SerializedName("budget") val budget: Int = 3000,
    @SerializedName("meeting_point") val meetingPoint: String = "",
    @SerializedName("level_required") val levelRequired: String = "Any",
    @SerializedName("description") val description: String = "",
    @SerializedName("max_capacity") val maxCapacity: Int = 6
)

data class TripCreatedResponseDto(
    @SerializedName("id") val id: Any? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("destination") val destination: String? = null,
    @SerializedName("starting_point") val startingPoint: String? = null,
    @SerializedName("dates") val dates: String? = null,
    @SerializedName("budget") val budget: Int? = null,
    @SerializedName("distance") val distance: String? = null,
    @SerializedName("duration") val duration: String? = null,
    @SerializedName("rider_count_display") val riderCountDisplay: String? = null
)

// Create Team DTOs
data class CreateTeamRequest(
    @SerializedName("name") val name: String,
    @SerializedName("destination") val destination: String,
    @SerializedName("starting_point") val startingPoint: String,
    @SerializedName("dates") val dates: String,
    @SerializedName("route") val route: String? = null,
    @SerializedName("budget") val budget: Int = 2500,
    @SerializedName("target") val target: Int = 6,
    @SerializedName("level") val level: String = "All levels",
    @SerializedName("distance") val distance: String = "",
    @SerializedName("duration") val duration: String = "",
    @SerializedName("meeting_point") val meetingPoint: String = "",
    @SerializedName("description") val description: String = ""
)

// Learning Progress DTO
data class LearningProgressDto(
    @SerializedName("resource_id") val resourceId: Int,
    @SerializedName("title") val title: String? = null,
    @SerializedName("user_id") val userId: Int? = null,
    @SerializedName("completed") val completed: Boolean = true,
    @SerializedName("completed_at") val completedAt: String? = null
)



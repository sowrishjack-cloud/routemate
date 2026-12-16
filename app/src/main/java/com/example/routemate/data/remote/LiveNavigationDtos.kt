package com.example.routemate.data.remote

import com.google.gson.annotations.SerializedName

// ==========================================
// LIVE GPS NAVIGATION & LOCATION SHARING DTOs
// ==========================================

data class UpdateRiderLocationRequest(
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("speed") val speed: Float = 0f,
    @SerializedName("bearing") val bearing: Float = 0f,
    @SerializedName("accuracy") val accuracy: Float = 0f,
    @SerializedName("is_sharing") val isSharing: Boolean = true,
    @SerializedName("timestamp") val timestamp: Long = System.currentTimeMillis()
)

data class LiveRiderLocationDto(
    @SerializedName("user_id") val userId: Int,
    @SerializedName("user_name") val userName: String,
    @SerializedName("user_avatar") val userAvatar: String? = null,
    @SerializedName("motorcycle") val motorcycle: String? = null,
    @SerializedName("motorcycle_cc") val motorcycleCc: Int? = null,
    @SerializedName("city_state") val cityState: String? = null,
    @SerializedName("is_verified") val isVerified: Boolean = false,
    @SerializedName("membership_status") val membershipStatus: String? = null,
    @SerializedName("latitude") val latitude: Double,
    @SerializedName("longitude") val longitude: Double,
    @SerializedName("speed") val speed: Float = 0f,
    @SerializedName("bearing") val bearing: Float = 0f,
    @SerializedName("accuracy") val accuracy: Float = 0f,
    @SerializedName("is_sharing") val isSharing: Boolean = true,
    @SerializedName("is_online") val isOnline: Boolean = true,
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("updated_seconds_ago") val updatedSecondsAgo: Int = 0
)

data class MeetingPointDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("trip_id") val tripId: Int = 0,
    @SerializedName("lat") val lat: Double = 0.0,
    @SerializedName("lng") val lng: Double = 0.0,
    @SerializedName("label") val label: String = "Dropped pin",
    @SerializedName("status") val status: String = "PENDING",
    @SerializedName("created_by") val createdBy: Int = 0,
    @SerializedName("suggested_by") val suggestedBy: Int = 0,
    @SerializedName("accepted_by") val acceptedBy: List<Int> = emptyList(),
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("trip_phase") val tripPhase: String? = null
)

data class RespondMeetingPointRequest(
    @SerializedName("action") val action: String
)

data class TripMeetingPointResponseDto(
    @SerializedName("trip_id") val tripId: Int,
    @SerializedName("creator_id") val creatorId: Int = 0,
    @SerializedName("trip_phase") val tripPhase: String = "PLANNING",
    @SerializedName("meeting_point") val meetingPoint: MeetingPointDto? = null
)

data class LiveTripLocationsResponseDto(
    @SerializedName("trip_id") val tripId: Int,
    @SerializedName("creator_id") val creatorId: Int = 0,
    @SerializedName("connected_rider_count") val connectedRiderCount: Int = 1,
    @SerializedName("title") val title: String = "RouteMate Trip",
    @SerializedName("destination") val destination: String = "",
    @SerializedName("starting_point") val startingPoint: String = "",
    @SerializedName("start_lat") val startLat: Double? = null,
    @SerializedName("start_lng") val startLng: Double? = null,
    @SerializedName("dest_lat") val destLat: Double? = null,
    @SerializedName("dest_lng") val destLng: Double? = null,
    @SerializedName("meeting_point") val meetingPoint: String = "",
    @SerializedName("trip_phase") val tripPhase: String = "PLANNING",
    @SerializedName("meeting_point_data") val meetingPointData: MeetingPointDto? = null,
    @SerializedName("riders") val riders: List<LiveRiderLocationDto> = emptyList()
)

data class UpdateMeetingPointRequest(
    @SerializedName("meeting_point") val meetingPoint: String = "",
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("lat") val lat: Double? = latitude,
    @SerializedName("lng") val lng: Double? = longitude,
    @SerializedName("label") val label: String? = null,
    @SerializedName("status") val status: String? = null
)

data class UpdateTripPhaseRequest(
    @SerializedName("phase") val phase: String,
    @SerializedName("force") val force: Boolean = false
)

data class UpdateTripPhaseResponseDto(
    @SerializedName("trip_id") val tripId: Int,
    @SerializedName("previous_phase") val previousPhase: String? = null,
    @SerializedName("trip_phase") val tripPhase: String,
    @SerializedName("already_in_phase") val alreadyInPhase: Boolean = false
)

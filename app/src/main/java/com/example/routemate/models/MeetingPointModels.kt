package com.example.routemate.models

import com.example.routemate.data.remote.CoordinatesDto
import com.example.routemate.data.remote.GeocodingResultDto
import com.example.routemate.data.remote.OsrmRouteResultDto

enum class NavigationEntryMode {
    DIRECT_TRIP,   // "Start Trip": direct source -> destination, no meeting point
    MEETING_POINT  // "Meeting Point": convergence Phase 1 -> Phase 2
}

enum class MeetingPointStatus {
    PENDING,
    CONFIRMED;

    companion object {
        fun fromString(value: String?): MeetingPointStatus {
            return when (value?.uppercase()) {
                "CONFIRMED" -> CONFIRMED
                else -> PENDING
            }
        }
    }
}

enum class TripPhase {
    PLANNING,
    TO_MEETING_POINT,
    TO_DESTINATION,
    COMPLETED;

    companion object {
        fun fromString(value: String?): TripPhase {
            return when (value?.uppercase()) {
                "TO_MEETING_POINT" -> TO_MEETING_POINT
                "TO_DESTINATION" -> TO_DESTINATION
                "COMPLETED" -> COMPLETED
                else -> PLANNING
            }
        }
    }
}

enum class RiderMeetingState {
    HEADING,
    ARRIVED,
    OFFLINE
}

data class MeetingPoint(
    val id: Long = 0L,
    val tripId: Int,
    val lat: Double,
    val lng: Double,
    val label: String,
    val status: MeetingPointStatus = MeetingPointStatus.PENDING,
    val suggestedBy: Int = 0,
    val acceptedBy: List<Int> = emptyList(),
    val updatedAt: String = ""
)

data class RiderProgress(
    val riderId: Int,
    val name: String,
    val avatarUrl: String? = null,
    val motorcycle: String? = null,
    val motorcycleCc: Int? = null,
    val cityState: String? = null,
    val isVerified: Boolean = false,
    val membershipStatus: String = "Team Member",
    val lat: Double,
    val lng: Double,
    val speed: Float = 0f,
    val heading: Float = 0f,
    val lastUpdate: String = "",
    val distanceToMeetingPoint: Double, // meters
    val etaToMeetingPoint: Double,      // minutes
    val state: RiderMeetingState,
    val isCurrentUser: Boolean = false,
    val updatedSecondsAgo: Int = 0
) {
    val location: CoordinatesDto get() = CoordinatesDto(lat, lng)
    val isOnline: Boolean get() = state != RiderMeetingState.OFFLINE
}

data class RiderPhase1Route(
    val riderId: Int,
    val riderName: String,
    val colorHex: String,
    val coordinates: List<List<Double>>,
    val distanceKm: Double,
    val durationMinutes: Double
)

data class SuggestedSpot(
    val label: String,
    val lat: Double,
    val lng: Double,
    val subtitle: String = "Route convergence"
)

data class MeetingPointUiState(
    val meetingPoint: MeetingPoint? = null,
    val isComputingConvergence: Boolean = false,
    val noNaturalMergeMessage: String? = null,
    val isSaving: Boolean = false,
    val isReverseGeocoding: Boolean = false,
    val isSearching: Boolean = false,
    val isMoveModeActive: Boolean = false,
    val showPickerSheet: Boolean = false,
    val showEditLabelDialog: Boolean = false,
    val showClearConfirmDialog: Boolean = false,
    val showStartPhase2ConfirmDialog: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<GeocodingResultDto> = emptyList(),
    val suggestedSpots: List<SuggestedSpot> = emptyList(),
    val error: String? = null
)

data class LiveNavigationUiState(
    val tripId: Int = 0,
    val entryMode: NavigationEntryMode = NavigationEntryMode.MEETING_POINT,
    val creatorId: Int = 0,
    val currentUserId: Int = 0,
    val connectedRiderCount: Int = 1,
    val startCity: String = "",
    val destCity: String = "",
    val startCoords: CoordinatesDto? = null,
    val destCoords: CoordinatesDto? = null,
    val tripPhase: TripPhase = TripPhase.PLANNING,
    val meetingPointState: MeetingPointUiState = MeetingPointUiState(),
    val phase1RiderRoutes: List<RiderPhase1Route> = emptyList(),
    val phase1Route: OsrmRouteResultDto? = null,
    val phase2Route: OsrmRouteResultDto? = null,
    val activeRoute: OsrmRouteResultDto? = null,
    val riderProgressList: List<RiderProgress> = emptyList(),
    val arrivalRadiusMeters: Float = 100f,
    val isLoadingRoute: Boolean = false,
    val isTransitioningPhase: Boolean = false,
    val routeError: String? = null,
    val statusBannerMessage: String? = null,
    val isSyncOffline: Boolean = false,
    val isAuthError: Boolean = false,
    val syncErrorMessage: String? = null,
    val lastPollTimestamp: Long = 0L,
    val showDebugOverlay: Boolean = false
) {
    val canModifyMeetingPoint: Boolean
        get() = entryMode == NavigationEntryMode.MEETING_POINT &&
            tripPhase != TripPhase.TO_DESTINATION &&
            tripPhase != TripPhase.COMPLETED

    val arrivedCount: Int
        get() = riderProgressList.count { it.state == RiderMeetingState.ARRIVED }

    val totalTrackedRiders: Int
        get() = maxOf(riderProgressList.size, 1)

    val allRidersArrived: Boolean
        get() = riderProgressList.isNotEmpty() &&
            riderProgressList.all { it.state == RiderMeetingState.ARRIVED }

    val hasCurrentUserAcceptedMp: Boolean
        get() = meetingPointState.meetingPoint?.acceptedBy?.contains(currentUserId) == true

    val canStartTripToDestination: Boolean
        get() = entryMode == NavigationEntryMode.MEETING_POINT &&
            tripPhase != TripPhase.TO_DESTINATION &&
            tripPhase != TripPhase.COMPLETED &&
            meetingPointState.meetingPoint != null &&
            !isTransitioningPhase &&
            !isLoadingRoute
}

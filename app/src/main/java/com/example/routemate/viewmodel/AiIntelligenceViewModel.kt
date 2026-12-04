package com.example.routemate.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.*
import com.example.routemate.data.repository.AiIntelligenceRepository
import com.example.routemate.data.repository.TeamRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AiIntelligenceModule(
    val title: String,
    val subtitle: String,
    val badge: String
) {
    TRIP_COST_PREDICTOR(
        title = "Trip Cost Predictor",
        subtitle = "OSRM distance, fuel, food & stay breakdown",
        badge = "Budget AI"
    ),
    RIDING_BEHAVIOUR(
        title = "Rider Behaviour",
        subtitle = "GPS speed consistency & telemetry score",
        badge = "Telemetry"
    ),
    RIDER_MATCHING(
        title = "Rider Trust & Compatibility",
        subtitle = "Preference matching & partner reliability",
        badge = "Matching"
    ),
    RIDER_SAFETY_ADVISOR(
        title = "Rider Safety Advisor",
        subtitle = "Weather, terrain, gear & concern levels",
        badge = "Safety AI"
    ),
    BEST_TIME_TO_RIDE(
        title = "Best Time to Ride",
        subtitle = "Open-Meteo departure window comparison",
        badge = "Weather"
    ),
    WEATHER_AWARE_PLANNING(
        title = "Weather-Aware Planning",
        subtitle = "Route-section weather & rider reliability",
        badge = "Route Plan"
    ),
    SMART_REST_STOPS(
        title = "Smart Rest Stops",
        subtitle = "Route break stops synced with trip members",
        badge = "Co-Rider Sync"
    )
}

data class AiIntelligenceUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val actionSuccess: String? = null,
    // Module 1: Matching
    val compatibilityData: LearnedCompatibilityResponseDto? = null,
    // Module 2: Best time
    val bestTimeData: BestTimePredictionDto? = null,
    // Module 3: Cost
    val costPredictionData: TripCostPredictionDto? = null,
    // Module 4: Behaviour
    val behaviourData: RidingBehaviourScoreDto? = null,
    val riderPreferences: RiderPreferencesDto? = null,
    val safetyAdvisorData: SafetyAdvisorResponseDto? = null,
    val weatherPlanningData: WeatherAwarePlanningResponseDto? = null,
    val smartRestStopsData: SmartRestStopsResponseDto? = null,
    // Module 6: Trust & Moderation
    val trustProfile: RiderTrustProfileDto? = null,
    val moderationData: ModerationDashboardDto? = null
)

class AiIntelligenceViewModel(
    private val repository: AiIntelligenceRepository = AiIntelligenceRepository(),
    private val teamRepository: TeamRepository = TeamRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiIntelligenceUiState())
    val uiState: StateFlow<AiIntelligenceUiState> = _uiState.asStateFlow()

    fun loadDashboardSummary(currentUserId: Int, defaultDestination: String = "Ooty") {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val compat = repository.getLearnedCompatibility(destination = defaultDestination).getOrNull()
            val bestTime = repository.getBestTimeToRide(defaultDestination).getOrNull()
            val behaviour = repository.getRidingBehaviourScore().getOrNull()
            val trust = if (currentUserId > 0) repository.getRiderTrustProfile(currentUserId).getOrNull() else null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    compatibilityData = compat ?: it.compatibilityData,
                    bestTimeData = bestTime ?: it.bestTimeData,
                    behaviourData = behaviour ?: it.behaviourData,
                    trustProfile = trust ?: it.trustProfile
                )
            }
        }
    }

    fun loadCompatibility(destination: String? = null, travelDate: String? = null, budget: Double? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getLearnedCompatibility(destination, travelDate, budget).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, compatibilityData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadBestTime(
        destination: String,
        startingLocation: String? = null,
        travelDate: String? = null,
        departureTime: String? = null
    ) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination name") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getBestTimeToRide(
                destination.trim(),
                startingLocation?.trim(),
                travelDate?.trim(),
                departureTime?.trim()
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, bestTimeData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun predictTripCost(
        distanceKm: Double,
        cc: Int,
        riders: Int,
        teamId: Int? = null,
        fuelPrice: Double = 103.0,
        startingLocation: String? = null,
        destination: String? = null,
        travelDays: Int? = null,
        mileageKmpl: Double? = null,
        accommodationBudget: Double? = null,
        foodBudget: Double? = null,
        otherExpenses: Double? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.predictTripCost(
                distanceKm, cc, riders, teamId, fuelPrice,
                startingLocation, destination, travelDays, mileageKmpl,
                accommodationBudget, foodBudget, otherExpenses
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, costPredictionData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadSafetyAdvisor(startingLocation: String, destination: String, travelDate: String? = null) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getSafetyAdvisor(startingLocation.trim(), destination.trim(), travelDate?.trim()).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, safetyAdvisorData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadWeatherAwarePlanning(startingLocation: String, destination: String, travelDate: String? = null) {
        if (startingLocation.isBlank() || destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter starting location and destination") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getWeatherAwarePlanning(startingLocation.trim(), destination.trim(), travelDate?.trim()).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, weatherPlanningData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadSmartRestStops(tripId: Int?, startingLocation: String, destination: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getSmartRestStops(tripId, startingLocation.trim(), destination.trim()).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, smartRestStopsData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun selectRestStop(tripId: Int, stop: SmartRestStopSuggestionDto, startingLocation: String, destination: String) {
        viewModelScope.launch {
            repository.selectRestStop(tripId, stop).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionSuccess = "Rest stop '${stop.placeName}' shared with trip members") }
                    loadSmartRestStops(tripId, startingLocation, destination)
                },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun respondRestStop(stopId: Int, decision: String, tripId: Int?, startingLocation: String, destination: String) {
        viewModelScope.launch {
            repository.respondRestStop(stopId, decision).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionSuccess = "Stop marked as $decision") }
                    loadSmartRestStops(tripId, startingLocation, destination)
                },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadRiderPreferences() {
        viewModelScope.launch {
            repository.getRiderPreferences().onSuccess { p ->
                _uiState.update { it.copy(riderPreferences = p) }
            }
        }
    }

    fun saveRiderPreferences(prefs: Map<String, Any>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.saveRiderPreferences(prefs).fold(
                onSuccess = { p -> _uiState.update { it.copy(isLoading = false, riderPreferences = p, actionSuccess = "Preferences updated") } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun analyzeBehaviourScore(tripId: Int? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getRidingBehaviourScore(tripId).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, behaviourData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadTrustAndModeration(targetUserId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val trustRes = if (targetUserId > 0) repository.getRiderTrustProfile(targetUserId) else null
            val modRes = repository.getModerationDashboard()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    trustProfile = trustRes?.getOrNull() ?: it.trustProfile,
                    moderationData = modRes.getOrNull() ?: it.moderationData,
                    errorMessage = modRes.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun moderateReview(reviewId: Int, decision: String, currentUserId: Int) {
        viewModelScope.launch {
            repository.decideFlaggedReview(reviewId, decision).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionSuccess = "Review marked as $decision") }
                    loadTrustAndModeration(currentUserId)
                },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun moderateProfile(flagId: Int, decision: String, currentUserId: Int) {
        viewModelScope.launch {
            repository.decideFlaggedProfile(flagId, decision).fold(
                onSuccess = {
                    _uiState.update { it.copy(actionSuccess = "Profile flag updated ($decision)") }
                    loadTrustAndModeration(currentUserId)
                },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, actionSuccess = null) }
    }
}

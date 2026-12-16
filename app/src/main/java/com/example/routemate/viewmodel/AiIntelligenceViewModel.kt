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
    FUEL_CALCULATOR(
        title = "AI Fuel Calculator",
        subtitle = "Calculate fuel needed, petrol cost & estimated fuel stops",
        badge = "Fuel AI"
    ),
    PRE_RIDE_CHECKLIST(
        title = "AI Pre-Ride Checklist",
        subtitle = "Bike, safety, document & travel checks saved per rider",
        badge = "Checklist"
    ),
    WEATHER_ADVISOR(
        title = "AI Weather Prediction & Travel Advisor",
        subtitle = "Find suitable travel days with weather predictions and smart riding advice.",
        badge = "Weather AI"
    ),
    TRIP_COST_PREDICTOR(
        title = "AI Trip Cost Predictor",
        subtitle = "Fuel, food, stay & tolls per-rider and group budget",
        badge = "Budget AI"
    ),
    RIDER_TRUST_COMPATIBILITY(
        title = "AI Rider Trust & Compatibility",
        subtitle = "Compare riding pace, reliability & rider compatibility",
        badge = "Matching"
    ),
    BEST_SEASON_TO_TRAVEL(
        title = "AI Best Season to Travel",
        subtitle = "Discover the ideal time to explore your destination.",
        badge = "Seasonal"
    ),
    RIDING_GEAR_ADVISOR(
        title = "AI Riding Gear Advisor",
        subtitle = "Get the right riding gear for your journey.",
        badge = "Gear AI"
    )
}

data class AiIntelligenceUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val actionSuccess: String? = null,
    // Existing / shared modules
    val compatibilityData: LearnedCompatibilityResponseDto? = null,
    val bestTimeData: BestTimePredictionDto? = null,
    val costPredictionData: TripCostPredictionDto? = null,
    val behaviourData: RidingBehaviourScoreDto? = null,
    val riderPreferences: RiderPreferencesDto? = null,
    val safetyAdvisorData: SafetyAdvisorResponseDto? = null,
    val weatherPlanningData: WeatherAwarePlanningResponseDto? = null,
    val smartRestStopsData: SmartRestStopsResponseDto? = null,
    val trustProfile: RiderTrustProfileDto? = null,
    val moderationData: ModerationDashboardDto? = null,
    // New 7 AI Intelligence modules
    val fuelCalculatorData: FuelCalculatorResponseDto? = null,
    val preRideChecklistData: PreRideChecklistResponseDto? = null,
    val weatherAdvisorData: WeatherAdvisorResponseDto? = null,
    val bestSeasonData: BestSeasonResponseDto? = null,
    val gearAdvisorData: GearAdvisorResponseDto? = null
)

class AiIntelligenceViewModel(
    private val repository: AiIntelligenceRepository = AiIntelligenceRepository(),
    private val teamRepository: TeamRepository = TeamRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiIntelligenceUiState())
    val uiState: StateFlow<AiIntelligenceUiState> = _uiState.asStateFlow()

    fun loadDashboardSummary(currentUserId: Int, defaultDestination: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val trust = if (currentUserId > 0) repository.getRiderTrustProfile(currentUserId).getOrNull() else null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    trustProfile = trust ?: it.trustProfile
                )
            }
        }
    }

    fun clearCompatibility() {
        _uiState.update { it.copy(compatibilityData = null, errorMessage = null) }
    }

    fun loadCompatibility(
        destination: String? = null,
        travelDate: String? = null,
        budget: Double? = null,
        experience: String? = null,
        ridingStyle: String? = null,
        ridingPace: String? = null,
        motorcycleCc: Int? = null,
        additionalPreferences: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getLearnedCompatibility(
                destination = destination,
                travelDate = travelDate,
                budget = budget,
                experience = experience,
                ridingStyle = ridingStyle,
                ridingPace = ridingPace,
                motorcycleCc = motorcycleCc,
                additionalPreferences = additionalPreferences
            ).fold(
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

    fun setValidationError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun calculateFuel(
        startLocation: String,
        destination: String,
        distanceKm: Double?,
        motorcycleModel: String,
        mileageKmPerL: Double,
        petrolPrice: Double,
        riders: Int
    ) {
        val hasManualDistance = distanceKm != null && distanceKm > 0
        if (!hasManualDistance && (startLocation.isBlank() || destination.isBlank())) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid Total Distance (km) or both Starting Location and Destination.")
            }
            return
        }
        if (mileageKmPerL <= 0 || petrolPrice <= 0) {
            _uiState.update { it.copy(errorMessage = "Bike mileage and petrol price must be greater than 0.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.calculateFuel(
                startLocation.trim(),
                destination.trim(),
                distanceKm,
                motorcycleModel.trim(),
                mileageKmPerL,
                petrolPrice,
                riders.coerceAtLeast(1)
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, fuelCalculatorData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadPreRideChecklist() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getPreRideChecklist().fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, preRideChecklistData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun togglePreRideChecklistItem(itemId: String) {
        val current = _uiState.value.preRideChecklistData ?: return
        val newCheckedIds = current.items.mapNotNull { item ->
            val nextChecked = if (item.id == itemId) !item.checked else item.checked
            if (nextChecked) item.id else null
        }
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            repository.savePreRideChecklist(newCheckedIds).fold(
                onSuccess = { data -> _uiState.update { it.copy(preRideChecklistData = data) } },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun resetPreRideChecklist() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.savePreRideChecklist(emptyList()).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, preRideChecklistData = data, actionSuccess = "Checklist reset") } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadWeatherAdvisor(
        startLocation: String?,
        destination: String,
        travelDate: String?,
        departureTime: String?
    ) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getWeatherAdvisor(
                startLocation?.trim()?.takeIf { it.isNotEmpty() },
                destination.trim(),
                travelDate?.trim()?.takeIf { it.isNotEmpty() },
                departureTime?.trim()?.takeIf { it.isNotEmpty() }
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, weatherAdvisorData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadBestSeason(
        destination: String,
        preferredMonth: String?,
        durationDays: Int?,
        startLocation: String?
    ) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getBestSeason(
                destination.trim(),
                preferredMonth?.trim()?.takeIf { it.isNotEmpty() },
                durationDays,
                startLocation?.trim()?.takeIf { it.isNotEmpty() }
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, bestSeasonData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun loadGearAdvisor(
        destination: String,
        travelMonth: String,
        durationDays: Int,
        terrain: String,
        expectedWeather: String,
        ridingExperience: String
    ) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getGearAdvisor(
                destination.trim(),
                travelMonth.trim(),
                durationDays.coerceAtLeast(1),
                terrain.trim(),
                expectedWeather.trim(),
                ridingExperience.trim()
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, gearAdvisorData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }
}

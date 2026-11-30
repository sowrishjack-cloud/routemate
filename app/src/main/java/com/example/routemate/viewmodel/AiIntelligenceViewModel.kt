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
    RIDER_MATCHING(
        title = "AI Rider Matching",
        subtitle = "Learned compatibility scores & model accuracy",
        badge = "ML Engine"
    ),
    BEST_TIME_TO_RIDE(
        title = "Best Time to Ride",
        subtitle = "Weather forecast, seasons & crowd predictions",
        badge = "Weather + Crowd"
    ),
    TRIP_COST_PREDICTOR(
        title = "Trip Cost Predictor",
        subtitle = "Distance, CC & regression budget estimates",
        badge = "Budget AI"
    ),
    RIDING_BEHAVIOUR(
        title = "Riding Behaviour Score",
        subtitle = "Smoothness, acceleration & speed discipline",
        badge = "Telemetry"
    ),
    AUTO_TEAM_BUILDER(
        title = "AI Auto Team Builder",
        subtitle = "Experience-balanced rider squad clustering",
        badge = "Clustering"
    ),
    TRUST_AND_SAFETY(
        title = "Rider Trust & Safety",
        subtitle = "Trust score, sentiment tags & spam moderation",
        badge = "Moderation"
    ),
    MEETING_POINT_ETA(
        title = "Meeting-Point Lateness",
        subtitle = "Live arrival ETA, delay & group-split alerts",
        badge = "Live ETA"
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
    // Module 5: Auto Team
    val autoTeamData: AutoTeamBuilderResponseDto? = null,
    val isCreatingTeam: Boolean = false,
    // Module 6: Trust & Moderation
    val trustProfile: RiderTrustProfileDto? = null,
    val moderationData: ModerationDashboardDto? = null,
    // Module 7: Meeting point ETA
    val meetingPointPrediction: MeetingPointPredictionResponseDto? = null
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

    fun loadBestTime(destination: String) {
        if (destination.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a destination name") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getBestTimeToRide(destination.trim()).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, bestTimeData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun predictTripCost(distanceKm: Double, cc: Int, riders: Int, teamId: Int? = null, fuelPrice: Double = 103.0) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.predictTripCost(distanceKm, cc, riders, teamId, fuelPrice).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, costPredictionData = data) } },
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

    fun buildAutoTeams(
        destination: String,
        startingCity: String,
        dates: String,
        budget: Int,
        style: String,
        experience: String,
        maxRiders: Int
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, actionSuccess = null) }
            repository.getAutoTeamRecommendations(
                destination = destination,
                startingCity = startingCity,
                dates = dates,
                budget = budget,
                ridingStyle = style,
                experienceLevel = experience,
                maxRiders = maxRiders
            ).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, autoTeamData = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun confirmAndCreateTeam(team: AutoRecommendedTeamDto, onCreated: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingTeam = true, errorMessage = null, actionSuccess = null) }
            val req = CreateTeamRequest(
                name = team.teamName,
                destination = team.destination,
                startingPoint = team.startingCity,
                dates = team.travelDates,
                route = "${team.startingCity} to ${team.destination}",
                budget = team.budget,
                target = team.maxCapacity,
                level = "Balanced",
                description = team.reasons.joinToString(". ")
            )
            teamRepository.createTeam(req).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isCreatingTeam = false,
                            actionSuccess = "Team '${team.teamName}' created! You can now invite matched riders from Teams."
                        )
                    }
                    onCreated()
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            isCreatingTeam = false,
                            errorMessage = e.localizedMessage ?: "Failed to create team"
                        )
                    }
                }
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

    fun loadMeetingPointPrediction(tripId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.getMeetingPointPrediction(tripId).fold(
                onSuccess = { data -> _uiState.update { it.copy(isLoading = false, meetingPointPrediction = data) } },
                onFailure = { e -> _uiState.update { it.copy(isLoading = false, meetingPointPrediction = null, errorMessage = e.localizedMessage) } }
            )
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, actionSuccess = null) }
    }
}

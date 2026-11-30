package com.example.routemate.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.remote.TeamMemberDto
import com.example.routemate.data.repository.TeamRepository
import com.example.routemate.data.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TripDetailsUiState(
    val isRequested: Boolean = false,
    val isMember: Boolean = false,
    val isOwnTeam: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMembers: Boolean = false,
    val teamMembers: List<TeamMemberDto> = emptyList(),
    val status: String? = null,
    val message: String? = null,
    val errorMessage: String? = null
)

class TripDetailsViewModel(
    private val repository: TripRepository = TripRepository(),
    private val teamRepository: TeamRepository = TeamRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(TripDetailsUiState())
    val uiState: StateFlow<TripDetailsUiState> = _uiState.asStateFlow()

    fun initialize(
        tripId: String,
        isTeam: Boolean,
        initialIsMember: Boolean = false,
        initialIsRequested: Boolean = false,
        initialIsOwnTeam: Boolean = false
    ) {
        _uiState.update {
            it.copy(
                isMember = initialIsMember,
                isRequested = initialIsRequested,
                isOwnTeam = initialIsOwnTeam,
                teamMembers = emptyList(),
                message = null,
                errorMessage = null
            )
        }
        if (isTeam) {
            loadTeamMembers(tripId)
        } else {
            checkStatus(tripId)
        }
    }

    fun loadTeamMembers(teamId: String) {
        _uiState.update { it.copy(isLoadingMembers = true) }
        viewModelScope.launch {
            val result = teamRepository.getTeamMembers(teamId)
            val currentUid = SessionManager.getInstanceOrNull()?.getUserId() ?: -1
            result.fold(
                onSuccess = { data ->
                    val members = data.members
                    val uidIsMember = currentUid > 0 && members.any { it.userId == currentUid }
                    _uiState.update {
                        it.copy(
                            isLoadingMembers = false,
                            teamMembers = members,
                            isMember = it.isMember || uidIsMember
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingMembers = false) }
                }
            )
        }
    }

    fun checkStatus(tripId: String) {
        viewModelScope.launch {
            val result = repository.getTripStatus(tripId)
            result.onSuccess { statusDto ->
                _uiState.update {
                    it.copy(
                        isRequested = statusDto.isRequested,
                        status = statusDto.status
                    )
                }
            }
        }
    }

    fun requestJoin(tripId: String, isTeam: Boolean = false) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            if (isTeam) {
                val result = teamRepository.joinTeam(tripId)
                result.fold(
                    onSuccess = { res ->
                        val alreadyMember = res.alreadyMember == true
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isMember = it.isMember || alreadyMember,
                                isRequested = !alreadyMember,
                                status = res.status ?: "pending",
                                message = when {
                                    alreadyMember -> "You are already a member of this team!"
                                    res.alreadyRequested == true -> "You already requested to join this team."
                                    else -> "Join request sent to the team leader!"
                                }
                            )
                        }
                        loadTeamMembers(tripId)
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Failed to submit join request"
                            )
                        }
                    }
                )
            } else {
                val result = repository.requestJoinTrip(tripId)
                result.fold(
                    onSuccess = { res ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRequested = true,
                                status = res.status ?: "pending",
                                message = if (res.alreadyRequested == true) "You already requested to join this ride." else "Join request sent to the ride creator!"
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Failed to submit ride request"
                            )
                        }
                    }
                )
            }
        }
    }
}


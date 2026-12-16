package com.example.routemate.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.CoordinatesDto
import com.example.routemate.data.remote.DynamicRoutingEngine
import com.example.routemate.data.remote.GeocodingResultDto
import com.example.routemate.data.repository.RiderRepository
import com.example.routemate.models.Rider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MatchUiState(
    val riders: List<Rider> = emptyList(),
    val isLoading: Boolean = false,
    val isSearchingSuggestions: Boolean = false,
    val suggestions: List<GeocodingResultDto> = emptyList(),
    val selectedCoords: CoordinatesDto? = null,
    val errorMessage: String? = null,
    val destination: String = "",
    val maxBudget: Float = 40000f,
    val experience: String = "Any"
)

class MatchViewModel(
    private val repository: RiderRepository = RiderRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MatchUiState(isLoading = true))
    val uiState: StateFlow<MatchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var suggestionJob: Job? = null

    init {
        loadRiders()
        com.example.routemate.data.remote.SessionManager.getInstanceOrNull()?.let { sm ->
            viewModelScope.launch {
                var lastUserId = sm.getUserId()
                sm.userIdFlow.collect { newUserId ->
                    if (newUserId != lastUserId) {
                        lastUserId = newUserId
                        _uiState.value = MatchUiState(isLoading = true)
                        loadRiders()
                    }
                }
            }
        }
    }

    fun loadRiders() {
        val current = _uiState.value
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            val result = repository.getRiders(
                destination = current.destination,
                maxBudget = current.maxBudget.toInt(),
                level = current.experience
            )

            result.fold(
                onSuccess = { riderList ->
                    val uniqueRiders = riderList
                        .filter { r ->
                            val n = r.name?.lowercase() ?: ""
                            !n.contains("bangalore road warriors") && !n.contains("179559")
                        }
                        .distinctBy {
                            val dest = it.destination?.trim()?.lowercase() ?: ""
                            val name = it.name?.trim()?.lowercase() ?: ""
                            val dates = it.dates?.trim()?.lowercase() ?: ""
                            "${dest}_${name}_$dates"
                        }
                    _uiState.update {
                        it.copy(
                            riders = uniqueRiders,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage ?: "Failed to connect to RouteMate server. Check network or server status."
                        )
                    }
                }
            )
        }
    }

    fun setDestination(dest: String) {
        _uiState.update { it.copy(destination = dest) }
        debounceSearch()
        fetchSuggestions(dest)
    }

    fun selectSuggestion(suggestion: GeocodingResultDto) {
        val shortName = suggestion.displayName.split(",").firstOrNull()?.trim() ?: suggestion.displayName
        _uiState.update {
            it.copy(
                destination = shortName,
                suggestions = emptyList(),
                isSearchingSuggestions = false,
                selectedCoords = CoordinatesDto(suggestion.latitude, suggestion.longitude)
            )
        }
        loadRiders()
    }

    fun clearDestination() {
        _uiState.update {
            it.copy(
                destination = "",
                suggestions = emptyList(),
                isSearchingSuggestions = false,
                selectedCoords = null
            )
        }
        loadRiders()
    }

    private fun fetchSuggestions(query: String) {
        suggestionJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(suggestions = emptyList(), isSearchingSuggestions = false) }
            return
        }
        suggestionJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingSuggestions = true) }
            delay(300)
            val list = DynamicRoutingEngine.searchSuggestions(query)
            _uiState.update { it.copy(suggestions = list, isSearchingSuggestions = false) }
        }
    }

    fun setMaxBudget(budget: Float) {
        _uiState.update { it.copy(maxBudget = budget) }
        debounceSearch()
    }

    fun setExperience(level: String) {
        _uiState.update { it.copy(experience = level) }
        loadRiders()
    }

    private fun debounceSearch() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            loadRiders()
        }
    }
}

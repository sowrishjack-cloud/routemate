package com.example.routemate.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.NotificationDto
import com.example.routemate.data.remote.NotificationPreferencesDto
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.repository.NotificationRepository
import com.example.routemate.data.repository.NotificationSyncBus
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NotificationUiState(
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
    val isLoading: Boolean = false,
    val isActionLoading: Boolean = false,
    val preferences: NotificationPreferencesDto = NotificationPreferencesDto(),
    val isLoadingPrefs: Boolean = false,
    val errorMessage: String? = null
)

class NotificationViewModel(
    private val repository: NotificationRepository = NotificationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    init {
        val sm = SessionManager.getInstanceOrNull()
        if (sm != null && sm.hasToken() && sm.getUserId() > 0) {
            loadNotifications()
            loadPreferences()
            syncFcmToken()
        }

        // Reset and reload on account switch / logout
        sm?.let { session ->
            viewModelScope.launch {
                var lastUserId = session.getUserId()
                session.userIdFlow.collect { newUserId ->
                    if (newUserId != lastUserId) {
                        lastUserId = newUserId
                        _uiState.value = NotificationUiState()
                        if (newUserId > 0 && session.hasToken()) {
                            loadNotifications()
                            loadPreferences()
                            syncFcmToken()
                        }
                    }
                }
            }
        }

        // Listen for incoming FCM foreground push events
        viewModelScope.launch {
            NotificationSyncBus.refreshEvents.collect {
                if (SessionManager.getInstanceOrNull()?.hasToken() == true) {
                    loadNotifications(silent = true)
                }
            }
        }

        // Periodic real-time unread sync while logged in (15s)
        viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val session = SessionManager.getInstanceOrNull()
                if (session != null && session.hasToken() && session.getUserId() > 0) {
                    refreshUnreadCount()
                }
            }
        }
    }

    fun loadNotifications(silent: Boolean = false) {
        if (!silent) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        }
        viewModelScope.launch {
            repository.getNotifications().fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            notifications = list,
                            unreadCount = list.count { n -> n.isRead == 0 },
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (silent) it.errorMessage else (err.localizedMessage ?: "Failed to load notifications")
                        )
                    }
                }
            )
        }
    }

    fun refreshUnreadCount() {
        viewModelScope.launch {
            repository.getUnreadCount().onSuccess { count ->
                val prev = _uiState.value.unreadCount
                _uiState.update { it.copy(unreadCount = count) }
                if (count != prev) {
                    loadNotifications(silent = true)
                }
            }
        }
    }

    fun markAsRead(id: Int) {
        _uiState.update { state ->
            val updated = state.notifications.map { if (it.id == id) it.copy(isRead = 1) else it }
            state.copy(notifications = updated, unreadCount = updated.count { it.isRead == 0 })
        }
        viewModelScope.launch {
            repository.markAsRead(id)
        }
    }

    fun markAllRead() {
        _uiState.update { state ->
            state.copy(
                notifications = state.notifications.map { it.copy(isRead = 1) },
                unreadCount = 0
            )
        }
        viewModelScope.launch {
            repository.markAllRead()
        }
    }

    fun clearAll() {
        _uiState.update { it.copy(isActionLoading = true) }
        viewModelScope.launch {
            repository.clearAll().fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(notifications = emptyList(), unreadCount = 0, isActionLoading = false)
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isActionLoading = false, errorMessage = err.localizedMessage)
                    }
                }
            )
        }
    }

    fun loadPreferences() {
        _uiState.update { it.copy(isLoadingPrefs = true) }
        viewModelScope.launch {
            repository.getPreferences().fold(
                onSuccess = { prefs ->
                    _uiState.update { it.copy(preferences = prefs, isLoadingPrefs = false) }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingPrefs = false) }
                }
            )
        }
    }

    fun updatePreferences(updated: NotificationPreferencesDto) {
        _uiState.update { it.copy(preferences = updated) }
        viewModelScope.launch {
            repository.updatePreferences(updated).onSuccess { saved ->
                _uiState.update { it.copy(preferences = saved) }
            }
        }
    }

    fun syncFcmToken() {
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank() && SessionManager.getInstanceOrNull()?.hasToken() == true) {
                    viewModelScope.launch {
                        repository.registerFcmToken(token)
                    }
                }
            }
        } catch (_: Throwable) {
            // FirebaseMessaging may be unavailable if google-services.json is missing
        }
    }
}

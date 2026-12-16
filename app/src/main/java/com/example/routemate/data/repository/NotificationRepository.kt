package com.example.routemate.data.repository

import com.example.routemate.data.remote.NotificationDto
import com.example.routemate.data.remote.NotificationPreferencesDto
import com.example.routemate.data.remote.RegisterFcmTokenRequest
import com.example.routemate.data.remote.RetrofitClient
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object NotificationSyncBus {
    private val _refreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val refreshEvents: SharedFlow<Unit> = _refreshEvents.asSharedFlow()

    fun triggerRefresh() {
        _refreshEvents.tryEmit(Unit)
    }
}

class NotificationRepository {
    suspend fun getNotifications(): Result<List<NotificationDto>> {
        return try {
            val res = RetrofitClient.getApiService().getNotifications()
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load notifications"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUnreadCount(): Result<Int> {
        return try {
            val res = RetrofitClient.getApiService().getUnreadNotificationCount()
            if (res.isSuccess && res.data != null) {
                Result.success(res.data.unreadCount)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load unread count"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAsRead(id: Int): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().markNotificationRead(id)
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to mark notification read"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllRead(): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().markAllNotificationsRead()
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to mark all notifications read"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAll(): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().clearAllNotifications()
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to clear notifications"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerFcmToken(token: String, deviceId: String? = null): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().registerFcmToken(
                RegisterFcmTokenRequest(fcmToken = token, deviceId = deviceId)
            )
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to register FCM token"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeFcmToken(token: String): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().removeFcmToken(
                RegisterFcmTokenRequest(fcmToken = token)
            )
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to remove FCM token"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPreferences(): Result<NotificationPreferencesDto> {
        return try {
            val res = RetrofitClient.getApiService().getNotificationPreferences()
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to load preferences"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(prefs: NotificationPreferencesDto): Result<NotificationPreferencesDto> {
        return try {
            val res = RetrofitClient.getApiService().updateNotificationPreferences(prefs)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to update preferences"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

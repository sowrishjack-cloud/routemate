package com.example.routemate.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.routemate.MainActivity
import com.example.routemate.R
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.repository.NotificationRepository
import com.example.routemate.data.repository.NotificationSyncBus
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RouteMateFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val sm = SessionManager.getInstanceOrNull()
        if (sm != null && sm.hasToken() && sm.getUserId() > 0) {
            serviceScope.launch {
                NotificationRepository().registerFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationSyncBus.triggerRefresh()

        val data = message.data
        val title = message.notification?.title ?: data["title"] ?: "RouteMate Update"
        val body = message.notification?.body ?: data["body"] ?: ""
        val type = data["type"] ?: "system"
        val actionRoute = data["action_route"] ?: ""
        val teamId = data["team_id"]?.toIntOrNull() ?: 0
        val tripId = data["trip_id"]?.toIntOrNull() ?: 0
        val requestId = data["request_id"]?.toIntOrNull() ?: 0
        val notifId = data["notification_id"]?.toIntOrNull() ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt()

        showNotification(title, body, type, actionRoute, teamId, tripId, requestId, notifId)
    }

    private fun showNotification(
        title: String,
        body: String,
        type: String,
        actionRoute: String,
        teamId: Int,
        tripId: Int,
        requestId: Int,
        notifId: Int
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannels(manager)

        val isSafety = type in setOf("sos_alert", "emergency_update", "safety_alert")
        val channelId = if (isSafety) CHANNEL_SAFETY else CHANNEL_GENERAL

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notif_action_route", actionRoute)
            putExtra("notif_team_id", teamId)
            putExtra("notif_trip_id", tripId)
            putExtra("notif_request_id", requestId)
            putExtra("notif_id", notifId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(if (isSafety) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(notifId, notification)
    }

    private fun ensureChannels(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val general = NotificationChannel(
                CHANNEL_GENERAL,
                "Ride & Team Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Team invites, ride requests, group chat, and trip updates"
            }
            val safety = NotificationChannel(
                CHANNEL_SAFETY,
                "Safety & Emergency Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "SOS alerts, weather warnings, and urgent safety notices"
            }
            manager.createNotificationChannel(general)
            manager.createNotificationChannel(safety)
        }
    }

    companion object {
        const val CHANNEL_GENERAL = "routemate_general"
        const val CHANNEL_SAFETY = "routemate_safety"
    }
}

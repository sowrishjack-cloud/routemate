package com.example.routemate.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.components.RiderAvatar
import com.example.routemate.data.remote.NotificationDto
import com.example.routemate.data.remote.NotificationPreferencesDto
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.example.routemate.viewmodel.NotificationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNotificationClick: (NotificationDto) -> Unit,
    viewModel: NotificationViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode
    var showClearConfirm by remember { mutableStateOf(false) }
    var showPrefsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadNotifications()
        viewModel.loadPreferences()
    }

    val bg = if (isDark) DarkBackground else IceBlue
    val cardBg = if (isDark) DarkSurface else Color.White
    val unreadBg = if (isDark) Color(0xFF15294A) else Color(0xFFEAF4FF)
    val titleColor = if (isDark) DarkTextPrimary else DeepNavy
    val subColor = if (isDark) DarkTextSecondary else Color.Gray

    Scaffold(
        containerColor = bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = if (isDark) DarkSurface else Color.White),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = titleColor)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Notifications", fontWeight = FontWeight.Bold, color = titleColor, fontSize = 18.sp)
                        if (state.unreadCount > 0) {
                            Surface(color = Color(0xFFE53935), shape = CircleShape) {
                                Text(
                                    text = "${state.unreadCount}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (state.unreadCount > 0) {
                        IconButton(onClick = { viewModel.markAllRead() }) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark all read", tint = if (isDark) Cyan else OceanBlue)
                        }
                    }
                    if (state.notifications.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear all", tint = subColor)
                        }
                    }
                    IconButton(onClick = { showPrefsDialog = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Notification Settings", tint = if (isDark) Cyan else OceanBlue)
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading && state.notifications.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = if (isDark) Cyan else OceanBlue
                    )
                }
                state.notifications.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = if (isDark) DarkSurface else Color(0xFFEAF4FF),
                            shape = CircleShape,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.NotificationsNone,
                                    contentDescription = null,
                                    tint = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Text("No notifications yet", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = titleColor)
                        Text(
                            "You'll see real-time alerts when riders create teams, join rides, send requests, or start live trips.",
                            fontSize = 13.sp,
                            color = subColor
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.notifications, key = { it.id }) { notif ->
                            val isUnread = notif.isRead == 0
                            Surface(
                                color = if (isUnread) unreadBg else cardBg,
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isUnread) viewModel.markAsRead(notif.id)
                                        onNotificationClick(notif)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (!notif.actorName.isNullOrBlank() || !notif.actorAvatar.isNullOrBlank()) {
                                        RiderAvatar(
                                            name = notif.actorName,
                                            avatarUrl = notif.actorAvatar,
                                            size = 44.dp
                                        )
                                    } else {
                                        Surface(
                                            color = (if (isDark) Cyan else OceanBlue).copy(alpha = 0.16f),
                                            shape = CircleShape,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = when (notif.type) {
                                                        "sos_alert", "emergency_update", "safety_alert" -> Icons.Default.Warning
                                                        "team_created", "team_joined", "team_left", "team_updated", "team_cancelled" -> Icons.Default.Groups
                                                        "team_chat" -> Icons.Default.ChatBubble
                                                        "trip_started", "rider_disconnected" -> Icons.Default.Navigation
                                                        else -> Icons.Default.Notifications
                                                    },
                                                    contentDescription = null,
                                                    tint = if (notif.type == "sos_alert") Color(0xFFE53935) else (if (isDark) Cyan else OceanBlue),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title ?: "Notification",
                                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = titleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isUnread) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isDark) Cyan else OceanBlue)
                                                )
                                            }
                                        }

                                        Text(
                                            text = notif.message ?: "",
                                            fontSize = 13.sp,
                                            color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.createdAt ?: "",
                                                fontSize = 11.sp,
                                                color = subColor
                                            )
                                            if (isUnread) {
                                                Text(
                                                    text = "Mark read",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDark) Cyan else OceanBlue,
                                                    modifier = Modifier.clickable { viewModel.markAsRead(notif.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = cardBg,
            title = { Text("Clear All Notifications?", fontWeight = FontWeight.Bold, color = titleColor) },
            text = { Text("This will remove all notifications from your Notification Centre.", color = subColor, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = subColor)
                }
            }
        )
    }

    if (showPrefsDialog) {
        NotificationPreferencesDialog(
            prefs = state.preferences,
            isDark = isDark,
            onDismiss = { showPrefsDialog = false },
            onSave = { updated ->
                viewModel.updatePreferences(updated)
                showPrefsDialog = false
            }
        )
    }
}

@Composable
private fun NotificationPreferencesDialog(
    prefs: NotificationPreferencesDto,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSave: (NotificationPreferencesDto) -> Unit
) {
    var draft by remember(prefs) { mutableStateOf(prefs) }
    val bg = if (isDark) DarkSurface else Color.White
    val titleColor = if (isDark) DarkTextPrimary else DeepNavy
    val subColor = if (isDark) DarkTextSecondary else Color.Gray

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = bg,
        title = { Text("Notification Settings", fontWeight = FontWeight.Bold, color = titleColor) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PrefToggleRow("New riding teams", draft.newTeam, titleColor) { draft = draft.copy(newTeam = it) }
                PrefToggleRow("Team member updates", draft.teamUpdates, titleColor) { draft = draft.copy(teamUpdates = it) }
                PrefToggleRow("Ride requests", draft.rideRequests, titleColor) { draft = draft.copy(rideRequests = it) }
                PrefToggleRow("Partner updates", draft.partnerUpdates, titleColor) { draft = draft.copy(partnerUpdates = it) }
                PrefToggleRow("Live trip events", draft.tripEvents, titleColor) { draft = draft.copy(tripEvents = it) }
                PrefToggleRow("Group & direct chat", draft.chatMessages, titleColor) { draft = draft.copy(chatMessages = it) }
                PrefToggleRow("Weather & safety alerts", draft.weatherSafety, titleColor) { draft = draft.copy(weatherSafety = it) }
                PrefToggleRow("Promotions & updates", draft.marketing, titleColor) { draft = draft.copy(marketing = it) }
                Text(
                    "Emergency SOS and account security alerts are always delivered.",
                    fontSize = 11.sp,
                    color = subColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = if (isDark) Cyan else OceanBlue)
            ) {
                Text("Save", color = if (isDark) DeepNavy else Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = subColor)
            }
        }
    )
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    textColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = textColor)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

package com.example.routemate.screens

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.components.TeamCard
import com.example.routemate.models.AppSettingsState
import com.example.routemate.models.Team
import com.example.routemate.data.remote.DynamicRoutingEngine
import com.example.routemate.ui.theme.*
import com.example.routemate.viewmodel.TeamsViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    onSelectTeam: (Team) -> Unit,
    onOpenChat: (Team) -> Unit = {},
    onOpenBudget: (Team) -> Unit = {},
    isProfileCompleted: Boolean = true,
    onCompleteProfileClick: () -> Unit = {},
    viewModel: TeamsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode

    var showTeamSelector by remember { mutableStateOf(false) }
    var teamSelectorAction by remember { mutableStateOf("chat") } // "chat" or "budget"
    var showCreateTeamDialog by remember { mutableStateOf(false) }
    var showProfileRequiredDialog by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = { viewModel.loadTeams() },
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDark) DarkBackground else IceBlue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Find Your Riding Team",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )

                Text(
                    "Join riders and enjoy the journey together.",
                    color = if (isDark) DarkTextSecondary else Color(0xFF5A6B87),
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.width(8.dp))

            IconButton(
                onClick = { viewModel.loadTeams() },
                enabled = !uiState.isLoading
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Cyan
                    )
                } else {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh Teams",
                        tint = if (isDark) Cyan else OceanBlue
                    )
                }
            }

            Button(
                onClick = {
                    if (!isProfileCompleted) {
                        showProfileRequiredDialog = true
                    } else {
                        showCreateTeamDialog = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Cyan else OceanBlue,
                    contentColor = if (isDark) DeepNavy else Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("+ Create Team", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!isProfileCompleted) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    Text(
                        "Complete your rider profile to access this feature.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onCompleteProfileClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Complete", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // --- TEAM ACTIVITIES SECTION ---
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Team Activities",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Group Chat Card
                TeamToolFeatureCard(
                    modifier = Modifier.weight(1f),
                    title = "Group Chat",
                    subtitle = "Stay connected with your team",
                    icon = Icons.Default.Chat,
                    badgeText = if (uiState.teams.isNotEmpty()) "${uiState.teams.size} Active" else null,
                    isDark = isDark,
                    onClick = {
                        if (uiState.teams.isEmpty()) {
                            // Let the user know no teams are loaded yet
                        } else if (uiState.teams.size == 1) {
                            onOpenChat(uiState.teams.first())
                        } else {
                            teamSelectorAction = "chat"
                            showTeamSelector = true
                        }
                    }
                )

                // Budget Splitter Card
                TeamToolFeatureCard(
                    modifier = Modifier.weight(1f),
                    title = "Budget Splitter",
                    subtitle = "Share trip expenses easily",
                    icon = Icons.Default.AccountBalanceWallet,
                    badgeText = "₹ Split",
                    isDark = isDark,
                    onClick = {
                        if (uiState.teams.isEmpty()) {
                            // Let the user know no teams are loaded yet
                        } else if (uiState.teams.size == 1) {
                            onOpenBudget(uiState.teams.first())
                        } else {
                            teamSelectorAction = "budget"
                            showTeamSelector = true
                        }
                    }
                )
            }
        }

        // Action success message (e.g. Joined Team)
        if (uiState.actionMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.15f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentGreen)
                    Text(
                        uiState.actionMessage ?: "",
                        color = AccentGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearActionMessage() }) {
                        Text("Dismiss", color = AccentGreen, fontSize = 11.sp)
                    }
                }
            }
        }

        // Server Connection Error Banner
        if (uiState.errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = uiState.errorMessage ?: "Failed to connect to backend",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.loadTeams() },
                        enabled = !uiState.isLoading,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Teams List / Loading / Error / Empty State
        if (uiState.isLoading && uiState.teams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Cyan)
            }
        } else if (uiState.errorMessage != null && uiState.teams.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        "Unable to load teams",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                    Text(
                        uiState.errorMessage ?: "Server error occurred. Please try again.",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.loadTeams() },
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (uiState.isLoading) "Retrying..." else "Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (uiState.teams.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "No teams available",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                    Text(
                        "Check back later for newly formed riding crews",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
            }
        } else {
            uiState.teams.forEach { team ->
                val currentUid = com.example.routemate.data.remote.SessionManager.getInstanceOrNull()?.getUserId() ?: -1
                TeamCard(
                    team = team,
                    onViewDetails = { onSelectTeam(team) },
                    onJoinTeam = { t ->
                        if (!isProfileCompleted) {
                            showProfileRequiredDialog = true
                        } else {
                            viewModel.joinTeam(t.id)
                        }
                    },
                    onOpenChat = { t -> onOpenChat(t) },
                    onOpenBudget = { t -> onOpenBudget(t) },
                    isJoinLoading = uiState.joiningTeamId == team.id,
                    isRequested = team.isRequested || uiState.requestedTeamIds.contains(team.id),
                    isMember = team.isMember,
                    isOwnTeam = currentUid > 0 && team.leaderId == currentUid
                )
            }
        }

        Text(
            "Live data loaded from RouteMate MySQL backend.",
            color = if (isDark) DarkTextSecondary else Color.Gray,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(10.dp))
        }
    }

    // Modal Team Selector Dialog if tool clicked from top with multiple teams
    if (showTeamSelector) {
        AlertDialog(
            onDismissRequest = { showTeamSelector = false },
            title = {
                Text(
                    text = if (teamSelectorAction == "chat") "Select Team for Group Chat" else "Select Team for Budget Splitter",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.teams, key = { it.id }) { team ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTeamSelector = false
                                    if (teamSelectorAction == "chat") {
                                        onOpenChat(team)
                                    } else {
                                        onOpenBudget(team)
                                    }
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurface else IceBlue.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        team.name ?: "Riding Crew",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (isDark) DarkTextPrimary else DeepNavy
                                    )
                                    Text(
                                        "${team.destination ?: "Scenic Route"} • ${team.members} riders",
                                        fontSize = 11.sp,
                                        color = if (isDark) DarkTextSecondary else Color.Gray
                                    )
                                }
                                Icon(
                                    imageVector = if (teamSelectorAction == "chat") Icons.Default.Chat else Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTeamSelector = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showProfileRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showProfileRequiredDialog = false },
            title = { Text("Profile Completion Required", fontWeight = FontWeight.Bold) },
            text = { Text("Complete your rider profile to access this feature.") },
            confirmButton = {
                Button(onClick = {
                    showProfileRequiredDialog = false
                    onCompleteProfileClick()
                }) {
                    Text("Complete Profile")
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileRequiredDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showCreateTeamDialog) {
        CreateTeamDialog(
            isDark = isDark,
            isLoading = uiState.isCreatingTeam,
            onDismiss = { showCreateTeamDialog = false },
            onSubmit = { name, destination, startPoint, dates, budget, target, level, distance, duration, meetingPoint, description ->
                viewModel.createTeam(
                    name = name,
                    destination = destination,
                    startingPoint = startPoint,
                    dates = dates,
                    budget = budget,
                    target = target,
                    level = level,
                    distance = distance,
                    duration = duration,
                    meetingPoint = meetingPoint,
                    description = description,
                    onSuccess = {
                        showCreateTeamDialog = false
                    }
                )
            }
        )
    }
}

@Composable
fun TeamToolFeatureCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String? = null,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFDCE6F5)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF087BCE), Color(0xFF079BB5))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (badgeText != null) {
                    Surface(
                        color = if (isDark) DarkBorder else IceBlue,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = if (isDark) DarkTextSecondary else Color.Gray,
                    lineHeight = 14.sp,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun CreateTeamDialog(
    isDark: Boolean,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, destination: String, startPoint: String, dates: String, budget: Int, target: Int, level: String, distance: String, duration: String, meetingPoint: String, description: String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var name by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startingPoint by remember { mutableStateOf("") }
    var dates by remember { mutableStateOf("") }
    var budgetStr by remember { mutableStateOf("") }
    var targetStr by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("All levels") }
    var distance by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var meetingPoint by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isDetectingLocation by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    val fetchLocation = {
        isDetectingLocation = true
        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    coroutineScope.launch(Dispatchers.IO) {
                        var placeName: String? = null
                        try {
                            val geocoder = Geocoder(context, Locale.getDefault())
                            @Suppress("DEPRECATION")
                            val addresses = geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                            val addr = addresses?.firstOrNull()
                            val candidate = addr?.locality ?: addr?.subLocality ?: addr?.subAdminArea ?: addr?.adminArea
                            if (!candidate.isNullOrBlank() && !com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(candidate)) {
                                placeName = candidate
                            }
                        } catch (_: Exception) {}

                        if (placeName == null) {
                            val resolved = DynamicRoutingEngine.reverseGeocode(loc.latitude, loc.longitude, "")
                            if (resolved.isNotBlank() && !com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(resolved)) {
                                placeName = resolved
                            }
                        }

                        withContext(Dispatchers.Main) {
                            if (!placeName.isNullOrBlank()) {
                                startingPoint = placeName
                                validationError = null
                            } else {
                                validationError = "Could not detect your city name. Please enter your starting city manually."
                            }
                            isDetectingLocation = false
                        }
                    }
                } else {
                    isDetectingLocation = false
                }
            }.addOnFailureListener {
                isDetectingLocation = false
            }
        } catch (e: SecurityException) {
            isDetectingLocation = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            fetchLocation()
        } else {
            validationError = "Location permission is required to detect current location"
        }
    }

    val levels = listOf("All levels", "Beginner", "Intermediate", "Advanced")

    val deepNavyBg = Color(0xFF101D35)
    val darkTealBg = Color(0xFF123B46)
    val brightCyan = Color(0xFF35C6D4)
    val tealAccent = Color(0xFF21B8B5)
    val softWhite = Color(0xFFF7FAFC)
    val lightGrey = Color(0xFFE8EEF3)

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val dialogScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = tween(220),
        label = "dialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220),
        label = "dialogAlpha"
    )

    val fieldShape = RoundedCornerShape(14.dp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = brightCyan,
        unfocusedBorderColor = if (isDark) Color(0xFF2B3E5C) else Color(0xFFCBD5E1),
        focusedLabelColor = brightCyan,
        unfocusedLabelColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
        focusedContainerColor = if (isDark) Color(0xFF0D172B) else softWhite,
        unfocusedContainerColor = if (isDark) Color(0xFF0D172B) else softWhite,
        focusedTextColor = if (isDark) softWhite else deepNavyBg,
        unfocusedTextColor = if (isDark) softWhite else deepNavyBg,
        cursorColor = brightCyan
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(vertical = 12.dp)
                .scale(dialogScale)
                .alpha(dialogAlpha),
            shape = RoundedCornerShape(24.dp),
            color = if (isDark) deepNavyBg else Color.White,
            border = BorderStroke(1.dp, if (isDark) darkTealBg else lightGrey),
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Premium Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(deepNavyBg, darkTealBg)
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(brightCyan.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GroupAdd,
                                    contentDescription = null,
                                    tint = brightCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Create Riding Team",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = softWhite
                                )
                                Text(
                                    text = "You will lead this ride & sync live GPS",
                                    fontSize = 12.sp,
                                    color = lightGrey.copy(alpha = 0.8f)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = softWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Scrollable Form Content
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AnimatedVisibility(
                        visible = validationError != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = validationError ?: "",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; validationError = null },
                        label = { Text("Team Name *") },
                        placeholder = { Text("e.g. Coastal Wanderers") },
                        leadingIcon = { Icon(Icons.Default.DirectionsBike, contentDescription = null, tint = tealAccent, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it; validationError = null },
                        label = { Text("Destination *") },
                        placeholder = { Text("e.g. Pondicherry") },
                        leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, tint = brightCyan, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = startingPoint,
                        onValueChange = { startingPoint = it; validationError = null },
                        label = { Text("Starting Point *") },
                        placeholder = { Text("e.g. Chennai Central") },
                        leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null, tint = tealAccent, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Current Location Action Button
                    OutlinedButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                fetchLocation()
                            } else {
                                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(tealAccent, brightCyan))),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = (if (isDark) darkTealBg else brightCyan).copy(alpha = if (isDark) 0.35f else 0.08f),
                            contentColor = if (isDark) brightCyan else darkTealBg
                        )
                    ) {
                        if (isDetectingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = brightCyan
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Detecting Current GPS Location...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Start from My Current Location", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Riding Dates (Calendar DateRangePicker)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Riding Dates *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) softWhite else deepNavyBg
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = dates,
                                onValueChange = {},
                                readOnly = true,
                                placeholder = { Text("Select travel dates") },
                                leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = brightCyan, modifier = Modifier.size(20.dp)) },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(fieldShape)
                                    .clickable { showDateRangePicker = true }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Estimated Budget (₹)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = if (isDark) softWhite else deepNavyBg
                            )
                            OutlinedTextField(
                                value = budgetStr,
                                onValueChange = { budgetStr = it.filter { c -> c.isDigit() }; validationError = null },
                                placeholder = { Text("e.g. 2500", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp)) },
                                prefix = { Text("₹ ", fontWeight = FontWeight.SemiBold) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Target Riders",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = if (isDark) softWhite else deepNavyBg
                            )
                            OutlinedTextField(
                                value = targetStr,
                                onValueChange = { targetStr = it.filter { c -> c.isDigit() }.take(2); validationError = null },
                                placeholder = { Text("e.g. 6", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Group, contentDescription = null, tint = brightCyan, modifier = Modifier.size(18.dp)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Distance (KM)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = if (isDark) softWhite else deepNavyBg
                            )
                            OutlinedTextField(
                                value = distance,
                                onValueChange = { distance = it },
                                placeholder = { Text("e.g. 350", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Route, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Duration",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                color = if (isDark) softWhite else deepNavyBg
                            )
                            OutlinedTextField(
                                value = duration,
                                onValueChange = { duration = it },
                                placeholder = { Text("e.g. 5 days", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, tint = brightCyan, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = fieldShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Rider Experience Level",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) softWhite else deepNavyBg
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            levels.forEach { lvl ->
                                val isSelected = (level == lvl)
                                val chipBg by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        if (isDark) Color(0xFF153D47) else Color(0xFFD7F2F1)
                                    } else {
                                        if (isDark) Color(0xFF0D172B) else lightGrey
                                    },
                                    animationSpec = tween(180),
                                    label = "chipBg"
                                )
                                val chipBorder by animateColorAsState(
                                    targetValue = if (isSelected) brightCyan else (if (isDark) Color(0xFF2B3E5C) else Color(0xFFCBD5E1)),
                                    animationSpec = tween(180),
                                    label = "chipBorder"
                                )
                                Surface(
                                    onClick = { level = lvl },
                                    shape = RoundedCornerShape(12.dp),
                                    color = chipBg,
                                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, chipBorder),
                                    shadowElevation = 0.dp
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 82.dp)
                                            .height(38.dp)
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lvl,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) (if (isDark) brightCyan else darkTealBg) else (if (isDark) lightGrey else deepNavyBg),
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Team Ride Description") },
                        placeholder = { Text("e.g. Weekend mountain ride with experienced riders") },
                        leadingIcon = {
                            Box(modifier = Modifier.padding(bottom = 36.dp)) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = tealAccent, modifier = Modifier.size(20.dp))
                            }
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = fieldShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Pinned Bottom Action Bar
                HorizontalDivider(color = if (isDark) Color(0xFF233452) else lightGrey)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF0D172B) else softWhite)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1))
                    ) {
                        Text(
                            text = "Cancel",
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) lightGrey else deepNavyBg
                        )
                    }

                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                validationError = "Please enter a team name"
                                return@Button
                            }
                            if (destination.isBlank()) {
                                validationError = "Please enter a destination"
                                return@Button
                            }
                            if (startingPoint.isBlank()) {
                                validationError = "Please enter or detect a starting point"
                                return@Button
                            }
                            if (dates.isBlank()) {
                                validationError = "Please enter riding dates"
                                return@Button
                            }
                            val budget = if (budgetStr.isNotBlank()) {
                                val b = budgetStr.toIntOrNull()
                                if (b == null || b <= 0) {
                                    validationError = "Estimated budget must be a positive number"
                                    return@Button
                                }
                                b
                            } else {
                                0
                            }
                            val target = if (targetStr.isNotBlank()) {
                                val t = targetStr.toIntOrNull()
                                if (t == null || t <= 0) {
                                    validationError = "Target riders must be a positive integer"
                                    return@Button
                                }
                                t
                            } else {
                                6
                            }
                            onSubmit(name, destination, startingPoint, dates, budget, target, level, distance, duration, meetingPoint, description)
                        },
                        enabled = !isLoading,
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(46.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(tealAccent, brightCyan)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Text("Publishing...", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Publish, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text("Publish", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val todayStartUtc = remember {
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val dateRangePickerState = rememberDateRangePickerState(
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= todayStartUtc
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sMillis = dateRangePickerState.selectedStartDateMillis
                        val eMillis = dateRangePickerState.selectedEndDateMillis ?: sMillis
                        if (sMillis != null && eMillis != null) {
                            if (eMillis < sMillis) {
                                validationError = "Ending date cannot be before starting date"
                            } else {
                                val fmtMonthDay = java.text.SimpleDateFormat("MMM d", java.util.Locale.ENGLISH).apply {
                                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                                }
                                val fmtFull = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.ENGLISH).apply {
                                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                                }
                                val startStr = fmtMonthDay.format(java.util.Date(sMillis))
                                val endStr = fmtFull.format(java.util.Date(eMillis))
                                dates = if (sMillis == eMillis) endStr else "$startStr - $endStr"
                                validationError = null
                            }
                        }
                        showDateRangePicker = false
                    },
                    enabled = dateRangePickerState.selectedStartDateMillis != null
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold, color = tealAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = dateRangePickerState,
                title = {
                    Text(
                        "Select Riding Dates",
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp),
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier.height(480.dp)
            )
        }
    }
}


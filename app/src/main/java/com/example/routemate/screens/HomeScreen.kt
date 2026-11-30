package com.example.routemate.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.example.routemate.components.ServerConfigDialog
import com.example.routemate.data.remote.ApiConstants
import com.example.routemate.data.remote.DynamicRoutingEngine
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.viewmodel.HomeViewModel
import com.example.routemate.viewmodel.RideRequestViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.R
import com.example.routemate.components.DestinationImageHelper
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PopularDestination(
    val name: String,
    val description: String,
    val imageRes: Int,
    val subtitle: String = "",
    val state: String = "",
    val region: String = "India",
    val category: String = "Mountain & Hill",
    val altitudeMeters: Int = 0,
    val difficulty: String = "Moderate",
    val permitRequired: String = "None",
    val hasAmsWarning: Boolean = false,
    val isFeatured: Boolean = false,
    val id: Int = 0
)

data class RecommendedRide(
    val route: String,
    val date: String,
    val distance: String,
    val budget: Int,
    val riders: String,
    val tripId: String = "1",
    val destination: String = "Pondicherry",
    val startingPoint: String = "Chennai",
    val duration: String = "3.5 hrs",
    val meetingPoint: String = "",
    val title: String = "Chennai → Pondicherry"
)

data class NearbyRiderItem(
    val id: String = "0",
    val name: String,
    val experience: String,
    val destination: String? = null,
    val avatarRes: Int = R.drawable.ic_avatar_1,
    val avatarUrl: String? = null,
    val motorcycleModel: String? = null,
    val location: String? = null,
    val connectionStatus: String = "none",
    val tripId: String = "1",
    val dates: String = "Upcoming",
    val distance: String = "100 km",
    val duration: String = "2 hrs",
    val budget: Int = 2500,
    val startingPoint: String = "Start",
    val meetingPoint: String = "",
    val riderCount: String = "1 rider",
    val title: String = "Rider Journey",
    val isVerified: Boolean = false
)

private data class BannerSlide(
    val tag: String,
    val headline: String,
    val subtitle: String,
    val imageRes: Int,
    val buttonText: String,
    val buttonTab: String
)

@Composable
fun HomeScreen(
    onNavigateToTab: (String) -> Unit,
    isTabActive: Boolean = true,
    onOpenEmergencySos: () -> Unit = {},
    onOpenIncomingRequests: () -> Unit = {},
    onOpenAiIntelligence: () -> Unit = {},
    onOpenAiPlanner: () -> Unit = {},
    onOpenAiSavedPlans: () -> Unit = {},
    onOpenDiscoverDestinations: (String?) -> Unit = {},
    onStartFullNavigation: (tripId: Int, startCity: String, destCity: String, meetingCity: String) -> Unit = { _, _, _, _ -> },
    homeViewModel: HomeViewModel = viewModel()
) {
    val homeUiState by homeViewModel.uiState.collectAsState()
    var showCreateTripDialog by remember { mutableStateOf(false) }

    val destinations = if (homeUiState.destinations.isNotEmpty()) {
        homeUiState.destinations
    } else {
        listOf(
            PopularDestination("Ooty", "Misty hills, tea estates & hairpin bends", R.drawable.dest_ooty),
            PopularDestination("Coorg", "Coffee plantations & lush green waterfalls", R.drawable.dest_coorg),
            PopularDestination("Munnar", "Endless tea valleys & cool mountain roads", R.drawable.dest_munnar),
            PopularDestination("Goa", "Coastal highways & beach sunsets", R.drawable.dest_goa),
            PopularDestination("Araku Valley", "Eastern ghats & scenic valley curves", R.drawable.dest_araku),
            PopularDestination("Pondicherry", "French colonial streets, Promenade & beaches", R.drawable.dest_pondicherry),
            PopularDestination("Yelagiri", "Hills, winding roads & green landscapes", R.drawable.dest_yelagiri)
        )
    }

    val recommendedRides = if (homeUiState.recommendedRides.isNotEmpty()) {
        homeUiState.recommendedRides.distinctBy {
            val dest = it.destination.lowercase().trim()
            val start = it.startingPoint.lowercase().trim()
            val route = it.route.lowercase().trim()
            if (dest.isNotBlank()) "$start->$dest" else route
        }
    } else {
        listOf(
            RecommendedRide("Coimbatore → Ooty", "Nov 20 - 22, 2026", "85 km", 4500, "5 / 6 riders", tripId = "3", destination = "Ooty", startingPoint = "Coimbatore", duration = "3 hrs"),
            RecommendedRide("Mysuru → Coorg", "Dec 12 - 14, 2026", "120 km", 3500, "4 / 6 riders", tripId = "6", destination = "Coorg", startingPoint = "Mysuru", duration = "3 hrs"),
            RecommendedRide("Madurai → Kodaikanal", "Dec 22 - 24, 2026", "120 km", 4000, "3 / 5 riders", tripId = "10", destination = "Kodaikanal", startingPoint = "Madurai", duration = "3.5 hrs"),
            RecommendedRide("Chennai → Pondicherry", "Dec 15 - 16, 2026", "160 km", 2500, "4 / 6 riders", tripId = "1", destination = "Pondicherry", startingPoint = "Chennai", duration = "3.5 hrs"),
            RecommendedRide("Hassan → Chikmagalur", "Dec 6 - 8, 2026", "80 km", 3800, "3 / 6 riders", tripId = "15", destination = "Chikmagalur", startingPoint = "Hassan", duration = "2 hrs")
        )
    }

    LaunchedEffect(isTabActive) {
        if (isTabActive) {
            homeViewModel.loadHomeFeed()
        }
    }

    val nearbyRiders = homeUiState.nearbyRiders.distinctBy { it.id.ifBlank { it.name.lowercase().trim() } }

    val screenBg = if (AppSettingsState.isDarkMode) DarkBackground else IceBlue

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBg)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Top Header with Options Bar in top right corner
        TopHeader(
            onNavigateToTab = onNavigateToTab,
            onOpenEmergencySos = onOpenEmergencySos,
            onOpenIncomingRequests = onOpenIncomingRequests,
            onOpenAiIntelligence = onOpenAiIntelligence,
            onOpenAiPlanner = onOpenAiPlanner,
            onStartFullNavigation = onStartFullNavigation
        )

        // Test Notification Live Banner if triggered
        AnimatedVisibility(
            visible = AppSettingsState.activeTestNotification != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (AppSettingsState.isDarkMode) DarkSurface else DeepNavy
                ),
                border = BorderStroke(1.5.dp, Cyan)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Cyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Live Ride Notification",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Cyan
                        )
                        Text(
                            AppSettingsState.activeTestNotification ?: "",
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }

                    IconButton(
                        onClick = { AppSettingsState.activeTestNotification = null },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 2. Large Automatic Sliding Hero Banner (5 Story-driven Slides)
        HeroBanner(onNavigateToTab = onNavigateToTab, isTabActive = isTabActive)

        // 3. Quick Action Cards (Includes Compact Plan Trip Shortcut)
        QuickActionSection(
            onNavigateToTab = onNavigateToTab,
            onOpenAiPlanner = onOpenAiPlanner
        )

        // 3b. RouteMate AI Intelligence Banner Card
        AiIntelligenceBannerCard(
            onOpenAiIntelligence = onOpenAiIntelligence,
            onOpenAiPlanner = onOpenAiPlanner,
            onOpenAiSavedPlans = onOpenAiSavedPlans
        )

        // 4. Popular Destinations Section
        PopularDestinationsSection(
            destinations = destinations,
            onOpenDiscover = onOpenDiscoverDestinations
        )

        // 5. Recommended Rides
        RecommendedRidesSection(
            rides = recommendedRides,
            onNavigateToTab = onNavigateToTab,
            onCreateTrip = { showCreateTripDialog = true }
        )

        // 6. Budget-focused Feature Card
        BudgetFeatureCard(onNavigateToTab = onNavigateToTab)

        // 7. Nearby Riders Section
        NearbyRidersSection(
            riders = nearbyRiders,
            onConnect = { rider ->
                homeViewModel.sendConnectionRequest(
                    rider = rider,
                    onSuccess = {
                        AppSettingsState.activeTestNotification = "Invitation sent to ${rider.name}!"
                    },
                    onError = { errMsg ->
                        AppSettingsState.activeTestNotification = errMsg
                    }
                )
            },
            onRefresh = { homeViewModel.loadHomeFeed() },
            onNavigateToTab = onNavigateToTab,
            onOpenIncomingRequests = onOpenIncomingRequests
        )

        Spacer(Modifier.height(10.dp))
    }

    if (showCreateTripDialog) {
        CreateTripDialog(
            isDark = AppSettingsState.isDarkMode,
            isLoading = homeUiState.isCreatingTrip,
            onDismiss = { showCreateTripDialog = false },
            onSubmit = { title, destination, startPoint, dates, distance, duration, budget, maxCapacity, level, description ->
                homeViewModel.createTrip(
                    title = title,
                    destination = destination,
                    startingPoint = startPoint,
                    dates = dates,
                    distance = distance,
                    duration = duration,
                    budget = budget,
                    maxCapacity = maxCapacity,
                    levelRequired = level,
                    description = description,
                    onSuccess = {
                        showCreateTripDialog = false
                    }
                )
            }
        )
    }
}

@Composable
private fun TopHeader(
    onNavigateToTab: (String) -> Unit,
    onOpenEmergencySos: () -> Unit = {},
    onOpenIncomingRequests: () -> Unit = {},
    onOpenAiIntelligence: () -> Unit = {},
    onOpenAiPlanner: () -> Unit = {},
    onStartFullNavigation: (tripId: Int, startCity: String, destCity: String, meetingCity: String) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager.getInstance(context) }
    val isLoggedIn by sessionManager.isLoggedIn.collectAsState()
    val rideRequestViewModel: RideRequestViewModel = viewModel()
    val reqState by rideRequestViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        rideRequestViewModel.loadPendingCount()
    }

    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var activeDialog by remember { mutableStateOf<String?>(null) }
    val isDark = AppSettingsState.isDarkMode
    val dialogBg = if (isDark) DarkSurface else Color.White
    val titleColor = if (isDark) DarkTextPrimary else DeepNavy
    val subtextColor = if (isDark) DarkTextSecondary else Color.Gray

    when (activeDialog) {
        "settings" -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = dialogBg,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Cyan.copy(alpha = 0.2f) else OceanBlue.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = if (isDark) Cyan else OceanBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text("RouteMate Settings", fontWeight = FontWeight.Bold, color = titleColor)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // SECTION 1: DARK MODE THEME
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                                            contentDescription = null,
                                            tint = if (isDark) Cyan else OceanBlue
                                        )
                                        Column {
                                            Text(
                                                "Dark Mode Theme",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = titleColor
                                            )
                                            Text(
                                                if (isDark) "Active: Midnight Obsidian Slate" else "Active: Ice Blue Light Theme",
                                                fontSize = 11.sp,
                                                color = subtextColor
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = AppSettingsState.isDarkMode,
                                        onCheckedChange = { AppSettingsState.isDarkMode = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Cyan,
                                            uncheckedThumbColor = Color.White,
                                            uncheckedTrackColor = Color.LightGray
                                        )
                                    )
                                }
                            }
                        }

                        // SECTION 2: PUSH NOTIFICATIONS
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = if (isDark) Cyan else OceanBlue
                                        )
                                        Column {
                                            Text(
                                                "Push Notifications",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = titleColor
                                            )
                                            Text(
                                                if (AppSettingsState.isPushNotificationsEnabled) "Receiving highway and ride alerts" else "Notifications muted",
                                                fontSize = 11.sp,
                                                color = subtextColor
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = AppSettingsState.isPushNotificationsEnabled,
                                        onCheckedChange = { AppSettingsState.isPushNotificationsEnabled = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Cyan
                                        )
                                    )
                                }

                                if (AppSettingsState.isPushNotificationsEnabled) {
                                    HorizontalDivider(color = if (isDark) DarkBorder else Color(0xFFDCE6F5))

                                    // Sub-feature 1: Ride alerts
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• Ride Invites & Join Requests", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isRideAlertsEnabled,
                                            onCheckedChange = { AppSettingsState.isRideAlertsEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    // Sub-feature 2: Weather alerts
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• Highway Weather & Fog Alerts", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isWeatherAlertsEnabled,
                                            onCheckedChange = { AppSettingsState.isWeatherAlertsEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    // Sub-feature 3: Team chat alerts
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• Team Chat & SOS Broadcasts", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isTeamChatAlertsEnabled,
                                            onCheckedChange = { AppSettingsState.isTeamChatAlertsEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            AppSettingsState.activeTestNotification = "⚡ New riding partner update! Check Incoming Requests for trip coordination."
                                        },
                                        modifier = Modifier.fillMaxWidth().height(36.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isDark) Cyan else OceanBlue,
                                            contentColor = if (isDark) DeepNavy else Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Send Test Push Notification", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // SECTION 3: LOCATION SERVICES
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = if (isDark) Cyan else OceanBlue
                                        )
                                        Column {
                                            Text(
                                                "Location Services",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = titleColor
                                            )
                                            Text(
                                                if (AppSettingsState.isLocationServicesEnabled) "High accuracy GNSS active" else "GPS disabled",
                                                fontSize = 11.sp,
                                                color = subtextColor
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = AppSettingsState.isLocationServicesEnabled,
                                        onCheckedChange = { AppSettingsState.isLocationServicesEnabled = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Cyan
                                        )
                                    )
                                }

                                if (AppSettingsState.isLocationServicesEnabled) {
                                    HorizontalDivider(color = if (isDark) DarkBorder else Color(0xFFDCE6F5))

                                    // Sub-feature 1: High Accuracy GPS
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• High-Accuracy Dual GNSS", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isHighAccuracyGpsEnabled,
                                            onCheckedChange = { AppSettingsState.isHighAccuracyGpsEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    // Sub-feature 2: Live Group Tracking
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• Auto-Share Location with Group", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isLiveRouteShareEnabled,
                                            onCheckedChange = { AppSettingsState.isLiveRouteShareEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    // Sub-feature 3: Battery Saver Mode
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("• Battery Saver Mode (Highway)", fontSize = 12.sp, color = titleColor)
                                        Switch(
                                            checked = AppSettingsState.isBatterySaverGpsEnabled,
                                            onCheckedChange = { AppSettingsState.isBatterySaverGpsEnabled = it },
                                            modifier = Modifier.scale(0.85f),
                                            colors = SwitchDefaults.colors(checkedTrackColor = Cyan)
                                        )
                                    }

                                    // GPS Telemetry Box
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFF061733), Color(0xFF0C3767))
                                                )
                                            )
                                            .padding(10.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.GpsFixed,
                                                    contentDescription = null,
                                                    tint = Cyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    "GPS Coordinates",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp,
                                                    color = Cyan
                                                )
                                            }
                                            Text(
                                                AppSettingsState.gpsCoordinates,
                                                fontSize = 10.sp,
                                                color = Color.White
                                            )
                                            Text(
                                                AppSettingsState.gpsAccuracy,
                                                fontSize = 10.sp,
                                                color = Color.White.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            AppSettingsState.gpsCoordinates = "13.0827° N, 80.2707° E (Refreshed now)"
                                            AppSettingsState.gpsAccuracy = "±2.4 meters • 23 Satellites Locked"
                                        },
                                        modifier = Modifier.fillMaxWidth().height(36.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (isDark) Cyan else OceanBlue),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = null,
                                            tint = if (isDark) Cyan else OceanBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Refresh GPS Telemetry",
                                            fontSize = 11.sp,
                                            color = if (isDark) Cyan else OceanBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // SECTION 4: BACKEND REST API SERVER
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dns,
                                        contentDescription = null,
                                        tint = if (isDark) Cyan else OceanBlue
                                    )
                                    Column {
                                        Text(
                                            "Backend Server (PHP / MySQL)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = titleColor
                                        )
                                        Text(
                                            ApiConstants.BASE_URL,
                                            fontSize = 11.sp,
                                            color = subtextColor
                                        )
                                    }
                                }

                                Button(
                                    onClick = { activeDialog = "server_config" },
                                    modifier = Modifier.fillMaxWidth().height(36.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDark) Cyan else OceanBlue,
                                        contentColor = if (isDark) DeepNavy else Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Configure Server IP / Mode", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // SECTION 5: ACCOUNT & AUTHENTICATION
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isDark) Cyan.copy(alpha = 0.2f) else OceanBlue.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = if (isDark) Cyan else OceanBlue,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                if (isLoggedIn) (sessionManager.getUserName() ?: "Rider") else "Guest Rider",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = titleColor
                                            )
                                            Text(
                                                if (isLoggedIn) (sessionManager.getUserEmail() ?: "") else "Not signed in",
                                                fontSize = 11.sp,
                                                color = subtextColor
                                            )
                                        }
                                    }

                                    Surface(
                                        color = if (isLoggedIn) AccentGreen.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            if (isLoggedIn) "Active Rider" else "Guest Mode",
                                            color = if (isLoggedIn) AccentGreen else Color.Gray,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(color = if (isDark) DarkBorder else Color(0xFFDCE6F5))

                                if (isLoggedIn) {
                                    Button(
                                        onClick = { showLogoutConfirm = true },
                                        modifier = Modifier.fillMaxWidth().height(38.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Log Out", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = { showLoginDialog = true },
                                        modifier = Modifier.fillMaxWidth().height(38.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isDark) Cyan else OceanBlue,
                                            contentColor = if (isDark) DeepNavy else Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sign In / Select Rider Account", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { activeDialog = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save & Close", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
        "server_config" -> {
            ServerConfigDialog(
                onDismiss = { activeDialog = null },
                onUrlSaved = { activeDialog = null }
            )
        }
        "map" -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = dialogBg,
                title = { Text("Interactive Route Map", fontWeight = FontWeight.Bold, color = titleColor) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("• Ooty Mountain Pass (Active)", color = titleColor)
                        Text("• Coorg Coffee Estate Trail", color = titleColor)
                        Text("• Munnar Tea Gardens Route", color = titleColor)
                        Text("• Goa Coastal Highway", color = titleColor)
                        Text("• Pondicherry ECR Ride", color = titleColor)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { activeDialog = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        )
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
        "notifications" -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                containerColor = dialogBg,
                title = { Text("Ride Notifications", fontWeight = FontWeight.Bold, color = titleColor) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("• Live notifications update here when riders send or accept ride requests.", color = titleColor)
                        Text("• Check Teams for newly scheduled rides and open seats.", color = titleColor)
                        Text("• Visit Discover Destinations for best-time weather forecasts.", color = titleColor)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { activeDialog = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        )
                    ) {
                        Text("Dismiss", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = dialogBg,
            icon = {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    "Log Out of RouteMate?",
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
            },
            text = {
                Text(
                    "You will be logged out of your rider profile (${sessionManager.getUserEmail() ?: sessionManager.getUserName() ?: "your account"}). You can continue exploring in Guest Mode or sign back in anytime.",
                    fontSize = 13.sp,
                    color = subtextColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeDialog = null
                        showLogoutConfirm = false
                        sessionManager.clearSession()
                        AppSettingsState.activeTestNotification = "👋 Logged out. Please sign in or continue as guest."
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Confirm Log Out", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancel", color = subtextColor)
                }
            }
        )
    }

    if (showLoginDialog) {
        AlertDialog(
            onDismissRequest = { showLoginDialog = false },
            containerColor = dialogBg,
            title = {
                Text("Select Rider Account", fontWeight = FontWeight.Bold, color = titleColor)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Choose a rider profile to sign in as:", fontSize = 12.sp, color = subtextColor)

                    listOf(
                        Triple(1, "Arjun Kumar", "arjun@routemate.dev"),
                        Triple(2, "Meera Rao", "meera@routemate.dev"),
                        Triple(3, "Karthik Raja", "karthik@routemate.dev"),
                        Triple(4, "Priya Sharma", "priya@routemate.dev")
                    ).forEach { (id, name, email) ->
                        OutlinedButton(
                            onClick = {
                                sessionManager.saveAuth(
                                    token = "jwt_token_user_$id",
                                    userId = id,
                                    email = email,
                                    name = name
                                )
                                showLoginDialog = false
                                AppSettingsState.activeTestNotification = "✨ Signed in as $name!"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(email, fontSize = 11.sp, color = subtextColor)
                                }
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLoginDialog = false }) {
                    Text("Cancel", color = subtextColor)
                }
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "RouteMate Logo",
                modifier = Modifier.size(44.dp),
                contentScale = ContentScale.Fit
            )

            Column {
                Text(
                    "RouteMate",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor,
                    maxLines = 1
                )
                Text(
                    "Find Your Ride. Share Your Journey.",
                    fontSize = 11.sp,
                    color = subtextColor,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Prominent Red Emergency SOS Button & Options bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onOpenEmergencySos,
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFD32F2F),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Emergency SOS",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text("SOS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }

            // Options bar from first attachment placed in top right corner
            Row(
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (isDark) listOf(DarkPillStart, DarkPillEnd) else listOf(Color(0xFF061733), Color(0xFF0C3767))
                        )
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                HeaderActionIcon(Icons.Default.Map, "Interactive Map") { onOpenAiPlanner() }
                HeaderActionIcon(Icons.Default.Settings, "Settings") { activeDialog = "settings" }
                HeaderActionIcon(Icons.Default.Notifications, "Notifications", badgeCount = reqState.pendingCount) { onOpenIncomingRequests() }
                HeaderActionIcon(Icons.Default.Psychology, "RouteMate AI Intelligence") { onOpenAiIntelligence() }
            }
        }
    }
}

private fun Modifier.scale(scale: Float): Modifier = this.then(
    Modifier.size((scale * 50).dp, (scale * 30).dp)
)

@Composable
private fun HeaderActionIcon(
    icon: ImageVector,
    description: String,
    badgeCount: Int = 0,
    onClick: () -> Unit
) {
    Box(contentAlignment = Alignment.TopEnd) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = Cyan,
                modifier = Modifier.size(17.dp)
            )
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
                    .align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun HeroBanner(
    onNavigateToTab: (String) -> Unit,
    isTabActive: Boolean = true
) {
    val slides = remember {
        listOf(
            BannerSlide(
                tag = "FIND RIDING PARTNERS",
                headline = "Find Your Riding Partners",
                subtitle = "Connect with friendly riders before starting your journey.",
                imageRes = R.drawable.riding_partners,
                buttonText = "Connect Now",
                buttonTab = "match"
            ),
            BannerSlide(
                tag = "EXPLORE DESTINATIONS",
                headline = "Explore New Destinations",
                subtitle = "Discover beautiful places, scenic roads, and unforgettable journeys.",
                imageRes = R.drawable.scenic_destination,
                buttonText = "Explore Places",
                buttonTab = "teams"
            ),
            BannerSlide(
                tag = "JOIN A RIDING TEAM",
                headline = "Your Team Is Waiting",
                subtitle = "Meet your riding crew. Your next adventure starts together.",
                imageRes = R.drawable.welcoming_ride_team,
                buttonText = "Join a Team",
                buttonTab = "teams"
            ),
            BannerSlide(
                tag = "RIDER MENTORSHIP",
                headline = "Ride With Confidence",
                subtitle = "Learn from experienced riders and prepare for safer trips.",
                imageRes = R.drawable.rider_mentorship,
                buttonText = "Get Rider Advice",
                buttonTab = "learn"
            ),
            BannerSlide(
                tag = "SHARE THE ADVENTURE",
                headline = "Every Journey Is Better Together",
                subtitle = "Find your people and create unforgettable travel memories.",
                imageRes = R.drawable.shared_adventure,
                buttonText = "Connect Now",
                buttonTab = "match"
            )
        )
    }

    // Infinite forward looping pager configuration
    val pageCount = 10_000
    val initialPage = pageCount / 2 // Starts at 5000 (5000 % 5 = 0, exactly slide 0)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })

    // Lifecycle-aware auto-scrolling: pauses when Home tab is inactive or user is dragging
    LaunchedEffect(pagerState, isTabActive) {
        if (!isTabActive) return@LaunchedEffect
        while (true) {
            delay(3500)
            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(
                    page = pagerState.currentPage + 1,
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { it }
            ) { page ->
                val slide = slides[page % slides.size]
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = slide.imageRes),
                        contentDescription = slide.headline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Subtle dark navy gradient overlay ensuring high contrast readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0x33000000),
                                        DeepNavy.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            slide.tag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Cyan,
                            letterSpacing = 1.sp
                        )

                        Text(
                            slide.headline,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            lineHeight = 24.sp
                        )

                        Text(
                            slide.subtitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onNavigateToTab(slide.buttonTab) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Cyan,
                                    contentColor = DeepNavy
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(slide.buttonText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Text(
                                "Explore Trips →",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { onNavigateToTab("teams") }
                            )
                        }
                    }
                }
            }

            // Page Indicator Dots at Bottom Left (smoothly animated & synchronized with infinite loop)
            val currentSlideIndex = pagerState.currentPage % slides.size
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val isCurrent = currentSlideIndex == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 22.dp else 6.dp,
                        animationSpec = tween(durationMillis = 300),
                        label = "dotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (isCurrent) Cyan else Color.White.copy(alpha = 0.5f),
                        animationSpec = tween(durationMillis = 300),
                        label = "dotColor"
                    )
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionSection(
    onNavigateToTab: (String) -> Unit,
    onOpenAiPlanner: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickCard(
            title = "Plan Trip",
            subtitle = "Route & fuel",
            icon = Icons.Default.AltRoute,
            route = "planner",
            modifier = Modifier.weight(1f),
            onNavigateToTab = { onOpenAiPlanner() }
        )

        QuickCard(
            title = "Find Riders",
            subtitle = "Connect solo",
            icon = Icons.Default.Search,
            route = "match",
            modifier = Modifier.weight(1f),
            onNavigateToTab = onNavigateToTab
        )

        QuickCard(
            title = "Join Team",
            subtitle = "Vacant seats",
            icon = Icons.Default.Groups,
            route = "teams",
            modifier = Modifier.weight(1f),
            onNavigateToTab = onNavigateToTab
        )
    }
}

@Composable
private fun QuickCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    route: String,
    modifier: Modifier = Modifier,
    onNavigateToTab: (String) -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    Card(
        modifier = modifier.clickable { onNavigateToTab(route) },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DarkSurface else Color.White
        ),
        border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDark) DarkSurfaceVariant else IceBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isDark) Cyan else OceanBlue,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )

            Text(
                subtitle,
                fontSize = 10.sp,
                color = if (isDark) DarkTextSecondary else Color.Gray
            )
        }
    }
}

@Composable
private fun PopularDestinationsSection(
    destinations: List<PopularDestination>,
    onOpenDiscover: (String?) -> Unit = {}
) {
    val isDark = AppSettingsState.isDarkMode
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Popular Destinations",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )
            Text(
                "Explore 140+ ➔",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Cyan else OceanBlue,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenDiscover(null) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
        ) {
            items(destinations) { destination ->
                Card(
                    modifier = Modifier
                        .width(220.dp)
                        .height(160.dp)
                        .clickable { onOpenDiscover(destination.name) },
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = destination.imageRes),
                            contentDescription = destination.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Subtle dark gradient overlay so text remains readable
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.35f),
                                            0.4f to Color.Black.copy(alpha = 0.15f),
                                            0.7f to DeepNavy.copy(alpha = 0.75f),
                                            1.0f to DeepNavy.copy(alpha = 0.95f)
                                        )
                                    )
                                )
                        )

                        // Top Badges
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (destination.altitudeMeters > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (destination.hasAmsWarning) Color(0xFFE65100).copy(alpha = 0.9f)
                                    else Color.Black.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        "⛰️ ${destination.altitudeMeters}m",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }

                            if (destination.difficulty.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.Black.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        destination.difficulty,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Text(
                                destination.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            if (destination.subtitle.isNotBlank()) {
                                Text(
                                    destination.subtitle,
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                destination.description,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 2,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendedRidesSection(
    rides: List<RecommendedRide>,
    onNavigateToTab: (String) -> Unit,
    onCreateTrip: () -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Rides for You",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )
            Button(
                onClick = onCreateTrip,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Cyan else OceanBlue,
                    contentColor = if (isDark) DeepNavy else Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create Trip", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        rides.forEach { ride ->
            val destQuery = if (!ride.destination.isNullOrBlank()) ride.destination else (ride.route ?: "")
            val imageRes = DestinationImageHelper.getDestinationImageRes(destQuery)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                ),
                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column {
                    val displayDest by produceState(
                        initialValue = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(
                            ride.destination.ifBlank { ride.route.split("→").lastOrNull()?.trim() },
                            "Scenic Ride"
                        ),
                        key1 = ride.destination,
                        key2 = ride.route
                    ) {
                        value = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                            ride.destination.ifBlank { ride.route.split("→").lastOrNull()?.trim() },
                            "Scenic Ride"
                        )
                    }
                    val displayRoute by produceState(
                        initialValue = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(
                            ride.startingPoint,
                            displayDest,
                            ride.route
                        ),
                        key1 = ride.startingPoint,
                        key2 = displayDest,
                        key3 = ride.route
                    ) {
                        val cleanStart = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                            ride.startingPoint.ifBlank { ride.route.split("→").firstOrNull()?.trim() },
                            "Starting location unavailable"
                        )
                        value = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(cleanStart, displayDest)
                    }

                    // Scenic Destination Banner Header (Requirement 1 & 5)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(125.dp)
                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    ) {
                        Image(
                            painter = painterResource(id = imageRes),
                            contentDescription = destQuery,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Gradient Overlay for text readability
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xFF101D40).copy(alpha = 0.75f))
                                    )
                                )
                        )
                        // Destination Tag Badge
                        Surface(
                            color = DeepNavy.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .padding(10.dp)
                                .align(Alignment.BottomStart)
                        ) {
                            Text(
                                text = displayDest,
                                color = Cyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = displayRoute,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) DarkTextPrimary else DeepNavy,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                "₹${ride.budget}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) Cyan else OceanBlue,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${ride.date ?: "Upcoming"} • ${ride.distance ?: "100 km"}",
                                fontSize = 12.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray
                            )
                            Text(
                                ride.riders ?: "1 rider",
                                fontSize = 12.sp,
                                color = AccentGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = { onNavigateToTab("teams") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) OceanBlue else DeepNavy,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("View Ride", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetFeatureCard(onNavigateToTab: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(OceanBlue, Cyan))
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "ADVENTURE WITHIN YOUR BUDGET",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DeepNavy,
                    letterSpacing = 0.5.sp
                )

                Text(
                    "Enter your budget and discover trips that fit your pocket.",
                    fontSize = 14.sp,
                    color = DeepNavy,
                    fontWeight = FontWeight.Medium
                )

                Button(
                    onClick = { onNavigateToTab("match") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepNavy,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Explore by Budget", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NearbyRidersSection(
    riders: List<NearbyRiderItem>,
    onConnect: (NearbyRiderItem) -> Unit,
    onRefresh: () -> Unit,
    onNavigateToTab: (String) -> Unit,
    onOpenIncomingRequests: () -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    val subtextColor = if (isDark) DarkTextSecondary else Color.Gray

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Nearby Riders",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )

            if (riders.isNotEmpty()) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh Nearby Riders",
                        tint = if (isDark) Cyan else OceanBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (riders.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                ),
                border = if (isDark) BorderStroke(1.dp, DarkBorder) else BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "No Riders",
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = "No Riders Nearby",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )

                    Text(
                        text = "No available riders found right now. Check again later or invite your friends to join RouteMate.",
                        fontSize = 12.sp,
                        color = subtextColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    OutlinedButton(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isDark) Cyan else OceanBlue),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Refresh",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Cyan else OceanBlue
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(riders, key = { it.id.ifBlank { it.name } }) { rider ->
                    Card(
                        modifier = Modifier.width(170.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DarkSurface else Color.White
                        ),
                        border = if (isDark) BorderStroke(1.dp, DarkBorder) else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Avatar
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF1E293B) else Color(0xFFEDF6FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = rider.avatarRes),
                                    contentDescription = rider.name,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            // Name & Verified Badge
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = rider.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isDark) DarkTextPrimary else DeepNavy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (rider.isVerified) {
                                    Spacer(Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }

                            // Experience Badge
                            Surface(
                                color = if (isDark) Color(0xFF1E293B) else Color(0xFFE0F2FE),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = rider.experience,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            // Motorcycle Model (if available)
                            if (!rider.motorcycleModel.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TwoWheeler,
                                        contentDescription = null,
                                        tint = if (isDark) Cyan else OceanBlue,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = rider.motorcycleModel,
                                        fontSize = 10.sp,
                                        color = subtextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Location (if available)
                            if (!rider.location.isNullOrBlank()) {
                                val cleanRiderLocation = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(
                                    rider.location,
                                    "Location unavailable"
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = cleanRiderLocation,
                                        fontSize = 10.sp,
                                        color = subtextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            // Connect Button with real-time status
                            when (rider.connectionStatus) {
                                "accepted" -> {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        colors = ButtonDefaults.buttonColors(
                                            disabledContainerColor = Color(0xFF10B981).copy(alpha = 0.15f),
                                            disabledContentColor = Color(0xFF10B981)
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Connected", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                "pending" -> {
                                    Button(
                                        onClick = {},
                                        enabled = false,
                                        colors = ButtonDefaults.buttonColors(
                                            disabledContainerColor = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0),
                                            disabledContentColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Request Sent", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                "received" -> {
                                    Button(
                                        onClick = onOpenIncomingRequests,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFF59E0B),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("Respond", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { onConnect(rider) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isDark) Cyan else OceanBlue,
                                            contentColor = if (isDark) DeepNavy else Color.White
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(32.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Connect", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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

@Composable
private fun CreateTripDialog(
    isDark: Boolean,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (title: String, destination: String, startPoint: String, dates: String, distance: String, duration: String, budget: Int, maxCapacity: Int, level: String, description: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startingPoint by remember { mutableStateOf("") }
    var dates by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") }
    var budgetStr by remember { mutableStateOf("") }
    var maxCapacityStr by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("Any") }
    var description by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(startingPoint, destination) {
        if (startingPoint.isNotBlank() && destination.isNotBlank()) {
            try {
                val route = DynamicRoutingEngine.fetchOsrmRoadRoute(startingPoint, destination)
                if (route != null) {
                    if (distance.isBlank()) distance = "${route.distanceKm.toInt()} km"
                    if (duration.isBlank()) duration = route.durationFormatted
                }
            } catch (_: Exception) {}
        }
    }

    val levels = listOf("Any", "Beginner", "Intermediate", "Experienced")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) DarkSurface else Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AddLocationAlt, contentDescription = null, tint = Cyan)
                Text(
                    "Create New Trip",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Publish a new motorcycle trip to RouteMate. Saved directly to MySQL database.",
                    fontSize = 12.sp,
                    color = if (isDark) DarkTextSecondary else Color.Gray
                )

                if (validationError != null) {
                    Text(
                        validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Trip Title *") },
                    placeholder = { Text("e.g. Coastal Sunrise Ride to Pondy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it; validationError = null },
                    label = { Text("Destination *") },
                    placeholder = { Text("e.g. Pondicherry") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = startingPoint,
                    onValueChange = { startingPoint = it; validationError = null },
                    label = { Text("Starting Point *") },
                    placeholder = { Text("e.g. Chennai Central") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dates,
                    onValueChange = { dates = it; validationError = null },
                    label = { Text("Trip Dates *") },
                    placeholder = { Text("e.g. Nov 15 - 17, 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = budgetStr,
                        onValueChange = { budgetStr = it.filter { c -> c.isDigit() } },
                        label = { Text("Est. Budget (₹)") },
                        placeholder = { Text("e.g. 2500") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxCapacityStr,
                        onValueChange = { maxCapacityStr = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Max Riders") },
                        placeholder = { Text("e.g. 6") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = distance,
                        onValueChange = { distance = it },
                        label = { Text("Distance") },
                        placeholder = { Text("e.g. 160 km") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it },
                        label = { Text("Duration") },
                        placeholder = { Text("e.g. 3.5 hrs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    "Experience Level Required:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) DarkTextPrimary else DeepNavy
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
                        Surface(
                            onClick = { level = lvl },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) (if (isDark) Cyan.copy(alpha = 0.25f) else OceanBlue.copy(alpha = 0.15f)) else (if (isDark) DarkSurfaceVariant else Color(0xFFF1F5F9)),
                            border = BorderStroke(1.5.dp, if (isSelected) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkBorder else Color(0xFFCBD5E1)))
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 80.dp)
                                    .height(40.dp)
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lvl,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkTextPrimary else DeepNavy),
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Trip Description") },
                    placeholder = { Text("Scenic coastal highway ride, fuel stops, and cafe meet...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        validationError = "Please enter a trip title"
                        return@Button
                    }
                    if (destination.isBlank()) {
                        validationError = "Please enter a destination"
                        return@Button
                    }
                    if (startingPoint.isBlank()) {
                        validationError = "Please enter a starting point"
                        return@Button
                    }
                    if (dates.isBlank()) {
                        validationError = "Please enter trip dates"
                        return@Button
                    }
                    val budget = budgetStr.toIntOrNull() ?: 2500
                    val maxCapacity = maxCapacityStr.toIntOrNull() ?: 6
                    val finalDistance = distance.ifBlank { "Not calculated yet" }
                    val finalDuration = duration.ifBlank { "Not calculated yet" }
                    onSubmit(title, destination, startingPoint, dates, finalDistance, finalDuration, budget, maxCapacity, level, description)
                },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) Cyan else OceanBlue,
                    contentColor = if (isDark) DeepNavy else Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = if (isDark) DeepNavy else Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text("Publish to MySQL", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = if (isDark) DarkTextSecondary else Color.Gray)
            }
        }
    )
}

@Composable
private fun AiIntelligenceBannerCard(
    onOpenAiIntelligence: () -> Unit,
    onOpenAiPlanner: () -> Unit,
    onOpenAiSavedPlans: () -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DarkSurface else Color.White
        ),
        border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(OceanBlue, Cyan)))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(OceanBlue, Cyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "RouteMate AI Intelligence",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color.White else DeepNavy
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Cyan.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "FREE & SMART",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OceanBlue,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Routes • Weather • Exact Fuel Budget",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                }

                IconButton(
                    onClick = onOpenAiSavedPlans,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = "Saved Plans",
                        tint = OceanBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Autonomous rule-based engine: calculate turn-by-turn routes on OpenStreetMap, check live rainfall & wind on Open-Meteo, and find compatible riders.",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = if (isDark) Color(0xFFCBD5E1) else DeepNavy.copy(alpha = 0.75f)
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenAiIntelligence,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "AI Intelligence", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenAiPlanner,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, OceanBlue),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AltRoute,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = OceanBlue
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Plan Trip", fontSize = 12.sp, color = OceanBlue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}



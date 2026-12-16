package com.example.routemate.navigation

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.routemate.components.AppBottomNavigation
import com.example.routemate.components.GpsActivationDialog
import com.example.routemate.data.remote.CoordinatesDto
import com.example.routemate.data.remote.GeneratedTripPlanDto
import com.example.routemate.data.remote.OsrmRouteResultDto
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.models.AppSettingsState
import com.example.routemate.models.Rider
import com.example.routemate.models.Team
import com.example.routemate.screens.*
import com.example.routemate.ui.theme.DarkBackground
import com.example.routemate.ui.theme.IceBlue
import com.example.routemate.utils.GpsActivationHelper
import kotlinx.coroutines.launch

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager.getInstance(context) }
    val isLoggedIn by sessionManager.isLoggedIn.collectAsState()
    val currentUserId by sessionManager.userIdFlow.collectAsState()
    val isProfileCompleted by sessionManager.profileCompletedFlow.collectAsState()

    val tabRoutes = remember { listOf("home", "match", "teams", "learn", "profile") }
    val pagerState = rememberPagerState(pageCount = { tabRoutes.size })
    val coroutineScope = rememberCoroutineScope()

    var selectedRider by remember { mutableStateOf<Rider?>(null) }
    var selectedTeam by remember { mutableStateOf<Team?>(null) }
    var isShowingTripDetails by remember { mutableStateOf(false) }
    var selectedChatTeam by remember { mutableStateOf<Team?>(null) }
    var selectedBudgetTeam by remember { mutableStateOf<Team?>(null) }
    var isShowingVerification by remember { mutableStateOf(false) }
    var isShowingReviews by remember { mutableStateOf(false) }
    var isShowingEmergencySos by remember { mutableStateOf(false) }
    var isShowingEmergencyHistory by remember { mutableStateOf(false) }
    var isShowingIncomingRequests by remember { mutableStateOf(false) }
    var isShowingNotifications by remember { mutableStateOf(false) }
    var isShowingSentRequests by remember { mutableStateOf(false) }
    var isShowingConnections by remember { mutableStateOf(false) }
    var selectedRideRequestId by remember { mutableStateOf<Int?>(null) }
    var selectedReviewUserId by remember { mutableStateOf(0) }
    var selectedReviewUserName by remember { mutableStateOf("") }
    var isShowingCreateProfile by remember(currentUserId) { mutableStateOf(false) }
    var allowLimitedPreview by remember(currentUserId) { mutableStateOf(false) }

    // AI Route Intelligence Overlays
    var isShowingAiIntelligence by remember { mutableStateOf(false) }
    var activeAiModule by remember { mutableStateOf<com.example.routemate.viewmodel.AiIntelligenceModule?>(null) }
    var isShowingAiPlanner by remember { mutableStateOf(false) }
    var isShowingAiSavedPlans by remember { mutableStateOf(false) }
    var activePlanForViewing by remember { mutableStateOf<GeneratedTripPlanDto?>(null) }
    var isShowingDestinationDiscovery by remember { mutableStateOf(false) }
    var prefilledDestinationForPlanner by remember { mutableStateOf<String?>(null) }

    // Full-Screen Motorcycle Live GPS Navigation Overlay
    var isShowingFullNavigation by remember { mutableStateOf(false) }
    var navTripId by remember { mutableStateOf(1) }
    var navEntryMode by remember { mutableStateOf(com.example.routemate.models.NavigationEntryMode.MEETING_POINT) }
    var navStartCity by remember { mutableStateOf("Chennai") }
    var navDestCity by remember { mutableStateOf("Ooty") }
    var navMeetingCity by remember { mutableStateOf("") }
    var navStartCoords by remember { mutableStateOf<CoordinatesDto?>(null) }
    var navDestCoords by remember { mutableStateOf<CoordinatesDto?>(null) }
    var navPrecomputedRoute by remember { mutableStateOf<OsrmRouteResultDto?>(null) }

    // Automatic Post-Login GPS Activation Check
    var hasCheckedGpsAfterLogin by rememberSaveable { mutableStateOf(false) }
    var showGpsPromptDialog by remember { mutableStateOf(false) }
    var detectedUserCity by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(isLoggedIn, currentUserId) {
        if (isLoggedIn && currentUserId > 0) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { tok ->
                    if (!tok.isNullOrBlank()) {
                        coroutineScope.launch {
                            com.example.routemate.data.repository.NotificationRepository().registerFcmToken(tok)
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        showGpsPromptDialog = false
        hasCheckedGpsAfterLogin = true
        coroutineScope.launch {
            val city = GpsActivationHelper.fetchCurrentCityName(context)
            if (!city.isNullOrBlank()) {
                detectedUserCity = city
                navStartCity = city
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (!GpsActivationHelper.isGpsEnabled(context)) {
                settingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            } else {
                showGpsPromptDialog = false
                hasCheckedGpsAfterLogin = true
                coroutineScope.launch {
                    val city = GpsActivationHelper.fetchCurrentCityName(context)
                    if (!city.isNullOrBlank()) {
                        detectedUserCity = city
                        navStartCity = city
                    }
                }
            }
        } else {
            showGpsPromptDialog = false
            hasCheckedGpsAfterLogin = true
        }
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn && !hasCheckedGpsAfterLogin) {
            val hasPerm = GpsActivationHelper.isLocationPermissionGranted(context)
            val gpsOn = GpsActivationHelper.isGpsEnabled(context)

            if (hasPerm && gpsOn) {
                hasCheckedGpsAfterLogin = true
                val city = GpsActivationHelper.fetchCurrentCityName(context)
                if (!city.isNullOrBlank()) {
                    detectedUserCity = city
                    navStartCity = city
                }
            } else {
                showGpsPromptDialog = true
            }
        }
    }

    var ratingTeamId by remember { mutableStateOf<Int?>(null) }
    var isShowingRiderFeedback by remember { mutableStateOf(false) }

    val hasActiveOverlay = isShowingTripDetails ||
            selectedChatTeam != null ||
            selectedBudgetTeam != null ||
            ratingTeamId != null ||
            isShowingRiderFeedback ||
            isShowingVerification ||
            isShowingReviews ||
            isShowingEmergencySos ||
            isShowingEmergencyHistory ||
            isShowingIncomingRequests ||
            isShowingNotifications ||
            isShowingSentRequests ||
            isShowingConnections ||
            selectedRideRequestId != null ||
            isShowingAiIntelligence ||
            isShowingAiPlanner ||
            isShowingAiSavedPlans ||
            activePlanForViewing != null ||
            isShowingFullNavigation ||
            isShowingDestinationDiscovery

    val navigateToTab: (String) -> Unit = remember(pagerState, tabRoutes, coroutineScope) {
        { route ->
            val resolvedRoute = when (route.lowercase()) {
                "search" -> "match"
                "riders" -> "teams"
                else -> route
            }
            val targetPageIndex = tabRoutes.indexOf(resolvedRoute)
            if (targetPageIndex in 0 until tabRoutes.size && targetPageIndex != pagerState.currentPage) {
                coroutineScope.launch {
                    pagerState.scrollToPage(targetPageIndex)
                }
            }
        }
    }

    BackHandler(enabled = hasActiveOverlay || pagerState.currentPage != 0) {
        when {
            isShowingDestinationDiscovery -> isShowingDestinationDiscovery = false
            isShowingFullNavigation -> isShowingFullNavigation = false
            activePlanForViewing != null -> activePlanForViewing = null
            isShowingAiSavedPlans -> isShowingAiSavedPlans = false
            isShowingAiPlanner -> isShowingAiPlanner = false
            isShowingRiderFeedback -> isShowingRiderFeedback = false
            ratingTeamId != null -> ratingTeamId = null
            activeAiModule != null -> activeAiModule = null
            isShowingAiIntelligence -> isShowingAiIntelligence = false
            isShowingCreateProfile -> isShowingCreateProfile = false
            selectedRideRequestId != null -> selectedRideRequestId = null
            isShowingIncomingRequests -> isShowingIncomingRequests = false
            isShowingNotifications -> isShowingNotifications = false
            isShowingSentRequests -> isShowingSentRequests = false
            isShowingConnections -> isShowingConnections = false
            isShowingEmergencyHistory -> isShowingEmergencyHistory = false
            isShowingEmergencySos -> isShowingEmergencySos = false
            isShowingVerification -> isShowingVerification = false
            isShowingReviews -> isShowingReviews = false
            selectedChatTeam != null -> selectedChatTeam = null
            selectedBudgetTeam != null -> selectedBudgetTeam = null
            isShowingTripDetails -> isShowingTripDetails = false
            pagerState.currentPage != 0 -> {
                coroutineScope.launch {
                    pagerState.scrollToPage(0)
                }
            }
        }
    }

    var authScreen by remember { mutableStateOf("login") }

    LaunchedEffect(isLoggedIn, currentUserId) {
        selectedRider = null
        selectedTeam = null
        isShowingTripDetails = false
        selectedChatTeam = null
        selectedBudgetTeam = null
        isShowingVerification = false
        isShowingReviews = false
        isShowingEmergencySos = false
        isShowingEmergencyHistory = false
        isShowingIncomingRequests = false
        isShowingNotifications = false
        isShowingSentRequests = false
        isShowingConnections = false
        selectedRideRequestId = null
        isShowingAiIntelligence = false
        activeAiModule = null
        isShowingAiPlanner = false
        isShowingAiSavedPlans = false
        activePlanForViewing = null
        isShowingDestinationDiscovery = false
        isShowingFullNavigation = false
        if (isLoggedIn) {
            hasCheckedGpsAfterLogin = false
            coroutineScope.launch { pagerState.scrollToPage(0) }
        }
    }

    if (!isLoggedIn) {
        if (authScreen == "signup") {
            SignUpScreen(
                onSignUpSuccess = { authScreen = "login" },
                onSignInClick = { authScreen = "login" }
            )
        } else {
            LoginScreen(
                onLoginSuccess = {
                    isShowingTripDetails = false
                    hasCheckedGpsAfterLogin = false
                    coroutineScope.launch {
                        pagerState.scrollToPage(0)
                    }
                },
                onCreateAccountClick = { authScreen = "signup" }
            )
        }
    } else {
        val userViewModelStoreOwner = remember(currentUserId) {
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        }
        DisposableEffect(userViewModelStoreOwner) {
            onDispose {
                userViewModelStoreOwner.viewModelStore.clear()
            }
        }

        CompositionLocalProvider(LocalViewModelStoreOwner provides userViewModelStoreOwner) {
        if ((!isProfileCompleted && !allowLimitedPreview) || isShowingCreateProfile) {
            CreateProfileScreen(
                isFirstTimeFlow = !isProfileCompleted,
                onProfileCompleted = {
                    allowLimitedPreview = false
                    isShowingCreateProfile = false
                    coroutineScope.launch {
                        pagerState.scrollToPage(0)
                    }
                },
                onPreviewHomeLimited = {
                    if (!isProfileCompleted) {
                        allowLimitedPreview = true
                        isShowingCreateProfile = false
                    } else {
                        isShowingCreateProfile = false
                    }
                },
                onLogoutClick = {
                    allowLimitedPreview = false
                    isShowingCreateProfile = false
                }
            )
        } else {
        if (showGpsPromptDialog) {
            GpsActivationDialog(
                onEnableLocation = {
                    val hasPerm = GpsActivationHelper.isLocationPermissionGranted(context)
                    if (!hasPerm) {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    } else {
                        settingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                },
                onEnterManually = {
                    showGpsPromptDialog = false
                    hasCheckedGpsAfterLogin = true
                },
                onDismiss = {
                    showGpsPromptDialog = false
                    hasCheckedGpsAfterLogin = true
                }
            )
        }

        Scaffold(
            containerColor = if (AppSettingsState.isDarkMode) DarkBackground else IceBlue,
            contentWindowInsets = if (hasActiveOverlay) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (!hasActiveOverlay) {
                    AppBottomNavigation(
                        pagerState = pagerState,
                        tabRoutes = tabRoutes,
                        onNavigateToTab = navigateToTab
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (hasActiveOverlay) PaddingValues(0.dp) else innerPadding)
            ) {
                if (isShowingFullNavigation) {
                    FullNavigationScreen(
                        tripId = navTripId,
                        entryMode = navEntryMode,
                        startingPointName = navStartCity,
                        destinationName = navDestCity,
                        meetingPointName = navMeetingCity,
                        initialStartCoords = navStartCoords,
                        initialDestCoords = navDestCoords,
                        initialRouteResult = navPrecomputedRoute,
                        onExitNavigation = { isShowingFullNavigation = false }
                    )
                } else if (isShowingRiderFeedback) {
                    RiderFeedbackScreen(
                        onBack = { isShowingRiderFeedback = false }
                    )
                } else if (isShowingDestinationDiscovery) {
                    DiscoverDestinationsScreen(
                        onBack = { isShowingDestinationDiscovery = false },
                        onPlanTripTo = { destinationName ->
                            isShowingDestinationDiscovery = false
                            prefilledDestinationForPlanner = destinationName
                            isShowingAiPlanner = true
                        }
                    )
                } else if (activePlanForViewing != null) {
                    AiTripResultScreen(
                        plan = activePlanForViewing!!,
                        onBack = { activePlanForViewing = null },
                        onOpenSavedPlans = {
                            activePlanForViewing = null
                            isShowingAiSavedPlans = true
                        }
                    )
                } else if (isShowingAiSavedPlans) {
                    AiSavedPlansScreen(
                        onBack = { isShowingAiSavedPlans = false },
                        onPlanSelected = { plan ->
                            isShowingAiSavedPlans = false
                            activePlanForViewing = plan
                        },
                        onOpenPlanner = {
                            isShowingAiSavedPlans = false
                            isShowingAiPlanner = true
                        }
                    )
                } else if (isShowingAiPlanner) {
                    AiTripPlannerScreen(
                        initialDestination = prefilledDestinationForPlanner,
                        onBack = {
                            isShowingAiPlanner = false
                            prefilledDestinationForPlanner = null
                        },
                        onPlanGenerated = { plan ->
                            activePlanForViewing = plan
                        },
                        onOpenSavedPlans = {
                            isShowingAiPlanner = false
                            isShowingAiSavedPlans = true
                        },
                        onOpenMatchScreen = {
                            isShowingAiPlanner = false
                            navigateToTab("match")
                        },
                        onStartFullNavigation = { tripId, start, dest, meeting, sCoords, dCoords, routeResult ->
                            isShowingAiPlanner = false
                            navTripId = tripId
                            navStartCity = start
                            navDestCity = dest
                            navMeetingCity = meeting
                            navStartCoords = sCoords
                            navDestCoords = dCoords
                            navPrecomputedRoute = routeResult
                            isShowingFullNavigation = true
                        }
                    )
                } else if (isShowingAiIntelligence) {
                    val activeMod = activeAiModule
                    when (activeMod) {
                        null -> com.example.routemate.screens.ai.AiIntelligenceDashboardScreen(
                            onBack = { isShowingAiIntelligence = false },
                            onOpenModule = { mod -> activeAiModule = mod },
                            onOpenStructuredTripPlanner = {
                                activeAiModule = null
                                isShowingAiIntelligence = false
                                isShowingAiPlanner = true
                            },
                            onOpenSavedPlans = {
                                activeAiModule = null
                                isShowingAiIntelligence = false
                                isShowingAiSavedPlans = true
                            }
                        )
                        com.example.routemate.viewmodel.AiIntelligenceModule.FUEL_CALCULATOR ->
                            com.example.routemate.screens.ai.FuelCalculatorScreen(
                                onBack = { activeAiModule = null }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.PRE_RIDE_CHECKLIST ->
                            com.example.routemate.screens.ai.PreRideChecklistScreen(
                                onBack = { activeAiModule = null }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.WEATHER_ADVISOR ->
                            com.example.routemate.screens.ai.WeatherAdvisorScreen(
                                onBack = { activeAiModule = null }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.TRIP_COST_PREDICTOR ->
                            com.example.routemate.screens.ai.TripCostPredictionScreen(
                                onBack = { activeAiModule = null }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.RIDER_TRUST_COMPATIBILITY ->
                            com.example.routemate.screens.ai.RiderMatchingAiScreen(
                                onBack = { activeAiModule = null },
                                onOpenRidersTab = {
                                    activeAiModule = null
                                    isShowingAiIntelligence = false
                                    navigateToTab("match")
                                }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.BEST_SEASON_TO_TRAVEL ->
                            com.example.routemate.screens.ai.BestSeasonScreen(
                                onBack = { activeAiModule = null }
                            )
                        com.example.routemate.viewmodel.AiIntelligenceModule.RIDING_GEAR_ADVISOR ->
                            com.example.routemate.screens.ai.RidingGearAdvisorScreen(
                                onBack = { activeAiModule = null }
                            )
                    }
                } else if (selectedRideRequestId != null) {
                    RideRequestDetailsScreen(
                        requestId = selectedRideRequestId!!,
                        onBack = { selectedRideRequestId = null }
                    )
                } else if (ratingTeamId != null) {
                    RatePartnersScreen(
                        teamId = ratingTeamId!!,
                        onBack = { ratingTeamId = null }
                    )
                } else if (isShowingNotifications) {
                    NotificationsScreen(
                        onBack = { isShowingNotifications = false },
                        onNotificationClick = { notif ->
                            isShowingNotifications = false
                            when (notif.actionRoute) {
                                "rate_partners" -> {
                                    if (notif.teamId != null && notif.teamId > 0) {
                                        ratingTeamId = notif.teamId
                                    }
                                }
                                "incoming_requests" -> isShowingIncomingRequests = true
                                "sent_requests" -> isShowingSentRequests = true
                                "accepted_connections" -> isShowingConnections = true
                                "team_details", "group_chat" -> navigateToTab("teams")
                                "live_navigation" -> isShowingConnections = true
                                "rider_verification" -> isShowingVerification = true
                                "profile" -> navigateToTab("profile")
                                "sos_alert" -> isShowingEmergencySos = true
                                else -> {
                                    when (notif.type) {
                                        "ride_request", "team_invite" -> isShowingIncomingRequests = true
                                        "request_accepted", "partner_connected" -> isShowingConnections = true
                                        "team_created", "team_joined", "team_left", "team_updated", "team_cancelled", "team_chat" -> navigateToTab("teams")
                                        "trip_completed_feedback" -> {
                                            if (notif.teamId != null && notif.teamId > 0) {
                                                ratingTeamId = notif.teamId
                                            }
                                        }
                                        "sos_alert", "emergency_update" -> isShowingEmergencySos = true
                                        else -> {}
                                    }
                                }
                            }
                        }
                    )
                } else if (isShowingIncomingRequests) {
                    IncomingRideRequestsScreen(
                        onBack = { isShowingIncomingRequests = false },
                        onViewDetails = { id -> selectedRideRequestId = id },
                        onViewSentRequests = {
                            isShowingIncomingRequests = false
                            isShowingSentRequests = true
                        },
                        onViewConnections = {
                            isShowingIncomingRequests = false
                            isShowingConnections = true
                        }
                    )
                } else if (isShowingSentRequests) {
                    SentRideRequestsScreen(
                        onBack = { isShowingSentRequests = false },
                        onViewIncomingRequests = {
                            isShowingSentRequests = false
                            isShowingIncomingRequests = true
                        },
                        onViewConnections = {
                            isShowingSentRequests = false
                            isShowingConnections = true
                        }
                    )
                } else if (isShowingConnections) {
                    AcceptedConnectionsScreen(
                        onBack = { isShowingConnections = false },
                        onViewIncomingRequests = {
                            isShowingConnections = false
                            isShowingIncomingRequests = true
                        },
                        onViewSentRequests = {
                            isShowingConnections = false
                            isShowingSentRequests = true
                        },
                        onOpenEmergencySos = { isShowingEmergencySos = true },
                        onOpenRiderFeedback = {
                            isShowingConnections = false
                            isShowingRiderFeedback = true
                        },
                        onOpenGroupChat = { teamId, teamName ->
                            isShowingConnections = false
                            selectedChatTeam = Team(
                                id = "$teamId",
                                name = teamName,
                                destination = "Destination",
                                dates = "Active Ride",
                                route = "Shared Route",
                                budget = 2500,
                                members = 2,
                                target = 6,
                                level = "All levels",
                                description = "Group Ride Chat"
                            )
                        },
                        onStartFullNavigation = { tripId, start, dest, meeting, mode ->
                            isShowingConnections = false
                            navTripId = tripId
                            navEntryMode = mode
                            navStartCity = start
                            navDestCity = dest
                            navMeetingCity = meeting
                            navStartCoords = null
                            navDestCoords = null
                            navPrecomputedRoute = null
                            isShowingFullNavigation = true
                        }
                    )
                } else if (isShowingEmergencySos) {
                    EmergencySosScreen(
                        onBack = { isShowingEmergencySos = false },
                        onOpenHistory = {
                            isShowingEmergencySos = false
                            isShowingEmergencyHistory = true
                        }
                    )
                } else if (isShowingEmergencyHistory) {
                    EmergencyHistoryScreen(
                        onBack = { isShowingEmergencyHistory = false }
                    )
                } else if (isShowingVerification) {
                    RiderVerificationScreen(
                        onBack = { isShowingVerification = false }
                    )
                } else if (isShowingReviews) {
                    RiderReviewsScreen(
                        riderId = selectedReviewUserId,
                        riderName = selectedReviewUserName,
                        onBack = { isShowingReviews = false }
                    )
                } else if (selectedChatTeam != null) {
                    GroupChatScreen(
                        team = selectedChatTeam!!,
                        onBack = { selectedChatTeam = null }
                    )
                } else if (selectedBudgetTeam != null) {
                    BudgetSplitterScreen(
                        team = selectedBudgetTeam!!,
                        onBack = { selectedBudgetTeam = null }
                    )
                } else if (isShowingTripDetails) {
                    val rider = selectedRider
                    val team = selectedTeam

                    val title = rider?.let { "${it.name}'s ${it.destination} Ride" }
                        ?: team?.name
                        ?: "RouteMate Trip Details"

                    val startingPoint = rider?.startingPoint ?: team?.startingPoint ?: "Chennai"
                    val destination = rider?.destination ?: team?.destination ?: "Pondicherry"
                    val date = rider?.dates ?: team?.dates ?: "Nov 8-9"
                    val distance = rider?.distance ?: team?.distance ?: "160 km"
                    val duration = rider?.duration ?: team?.duration ?: "3.5 hrs"
                    val budget = rider?.budget ?: team?.budget ?: 2500
                    val meetingPoint = rider?.meetingPoint ?: team?.meetingPoint ?: ""
                    val riderCount = rider?.let { "1 rider (${it.level})" }
                        ?: team?.let { "${it.members} of ${it.target} riders" }
                        ?: "Group Ride"

                    TripDetailsScreen(
                        tripId = rider?.id ?: team?.id ?: "1",
                        title = title,
                        startingPoint = startingPoint,
                        destination = destination,
                        date = date,
                        distance = distance,
                        duration = duration,
                        budget = budget,
                        meetingPoint = meetingPoint,
                        riderCount = riderCount,
                        onBack = { isShowingTripDetails = false },
                        onOpenEmergencySos = { isShowingEmergencySos = true },
                        onStartLiveNavigation = {
                            navTripId = rider?.teamId ?: team?.id?.toIntOrNull() ?: rider?.id?.toIntOrNull() ?: 1
                            navStartCity = startingPoint
                            navDestCity = destination
                            navMeetingCity = meetingPoint
                            navStartCoords = null
                            navDestCoords = null
                            navPrecomputedRoute = null
                            isShowingFullNavigation = true
                        },
                        isTeam = team != null && rider == null,
                        initialIsMember = team?.isMember == true,
                        initialIsRequested = team?.isRequested == true,
                        initialIsOwnTeam = team != null && rider == null && currentUserId > 0 && team.leaderId == currentUserId,
                        isProfileCompleted = isProfileCompleted,
                        onCompleteProfileClick = { isShowingCreateProfile = true }
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = true,
                        beyondViewportPageCount = 0,
                        pageSpacing = 0.dp,
                        key = { tabRoutes[it] }
                    ) { pageIndex ->
                        when (pageIndex) {
                            0 -> HomeScreen(
                                onNavigateToTab = navigateToTab,
                                isTabActive = pagerState.currentPage == 0,
                                onOpenEmergencySos = { isShowingEmergencySos = true },
                                onOpenIncomingRequests = { isShowingIncomingRequests = true },
                                onOpenNotifications = { isShowingNotifications = true },
                                onOpenAiIntelligence = {
                                    isShowingAiPlanner = false
                                    isShowingDestinationDiscovery = false
                                    activeAiModule = null
                                    isShowingAiIntelligence = true
                                },
                                onOpenAiPlanner = {
                                    activeAiModule = null
                                    isShowingAiIntelligence = false
                                    isShowingDestinationDiscovery = false
                                    isShowingAiPlanner = true
                                },
                                onOpenAiSavedPlans = {
                                    activeAiModule = null
                                    isShowingAiIntelligence = false
                                    isShowingAiPlanner = false
                                    isShowingAiSavedPlans = true
                                },
                                onOpenDiscoverDestinations = { prefill ->
                                    activeAiModule = null
                                    isShowingAiIntelligence = false
                                    if (prefill != null) {
                                        prefilledDestinationForPlanner = prefill
                                        isShowingAiPlanner = true
                                    } else {
                                        isShowingDestinationDiscovery = true
                                    }
                                }
                            )
                            1 -> MatchScreen(
                                onSelectRider = { rider ->
                                    selectedRider = rider
                                    selectedTeam = null
                                    isShowingTripDetails = true
                                },
                                onOpenIncomingRequests = { isShowingIncomingRequests = true },
                                onOpenSentRequests = { isShowingSentRequests = true },
                                onOpenConnections = { isShowingConnections = true },
                                isProfileCompleted = isProfileCompleted,
                                onCompleteProfileClick = { isShowingCreateProfile = true }
                            )
                            2 -> TeamsScreen(
                                onSelectTeam = { team ->
                                    selectedTeam = team
                                    selectedRider = null
                                    isShowingTripDetails = true
                                },
                                onOpenChat = { team ->
                                    selectedChatTeam = team
                                },
                                onOpenBudget = { team ->
                                    selectedBudgetTeam = team
                                },
                                isProfileCompleted = isProfileCompleted,
                                onCompleteProfileClick = { isShowingCreateProfile = true }
                            )
                            3 -> LearnScreen()
                            4 -> ProfileScreen(
                                onOpenVerification = { isShowingVerification = true },
                                onOpenReviews = { id, name ->
                                    selectedReviewUserId = id
                                    selectedReviewUserName = name
                                    isShowingReviews = true
                                },
                                onOpenEmergencySos = { isShowingEmergencySos = true },
                                onOpenRiderFeedback = { isShowingRiderFeedback = true },
                                onOpenEmergencyHistory = { isShowingEmergencyHistory = true },
                                onCompleteProfileClick = { isShowingCreateProfile = true }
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

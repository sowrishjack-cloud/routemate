package com.example.routemate.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.BuildConfig
import com.example.routemate.data.remote.*
import com.example.routemate.data.repository.LiveNavigationRepository
import com.example.routemate.models.*
import com.example.routemate.services.LiveLocationHolder
import com.example.routemate.services.RiderGpsData
import com.example.routemate.services.RiderLocationService
import com.example.routemate.ui.theme.*
import com.example.routemate.utils.GpsActivationHelper
import com.example.routemate.utils.MotorcycleMarkerHelper
import com.example.routemate.utils.RiderMarkerType
import com.example.routemate.utils.RouteConvergenceEngine
import com.example.routemate.viewmodel.LiveNavigationViewModel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.abs

enum class MapCameraMode {
    FOLLOW_RIDER,
    VIEW_FULL_ROUTE,
    FREE_EXPLORE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullNavigationScreen(
    tripId: Int,
    entryMode: NavigationEntryMode = NavigationEntryMode.MEETING_POINT,
    startingPointName: String = "",
    destinationName: String = "",
    meetingPointName: String = "",
    initialStartCoords: CoordinatesDto? = null,
    initialDestCoords: CoordinatesDto? = null,
    initialRouteResult: OsrmRouteResultDto? = null,
    onExitNavigation: () -> Unit
) {
    BackHandler { onExitNavigation() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = AppSettingsState.isDarkMode
    val liveRepository = remember { LiveNavigationRepository() }
    val navViewModel: LiveNavigationViewModel = viewModel()
    val uiState by navViewModel.uiState.collectAsState()

    val currentUserId = remember(context) {
        SessionManager.getInstance(context).getUserId()
    }

    val gpsData by LiveLocationHolder.locationFlow.collectAsState()

    var cameraMode by remember { mutableStateOf(MapCameraMode.VIEW_FULL_ROUTE) }
    var isSharingActive by remember { mutableStateOf(true) }
    var activeMapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var triggerFitCameraCounter by remember { mutableIntStateOf(1) }
    var showRiderProgressSheet by remember { mutableStateOf(false) }
    var tappedMarkerCallout by remember { mutableStateOf<String?>(null) }
    var selectedRiderProfile by remember { mutableStateOf<RiderProgress?>(null) }
    var isTopPanelExpanded by rememberSaveable { mutableStateOf(true) }
    var topDragAccumulated by remember { mutableFloatStateOf(0f) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isGpsProviderEnabled by remember {
        mutableStateOf(GpsActivationHelper.isGpsEnabled(context))
    }
    var lastAutoFittedSignature by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        isGpsProviderEnabled = GpsActivationHelper.isGpsEnabled(context)
        if (granted) safeStartLocationService(context, tripId)
    }

    LaunchedEffect(tripId, hasPermission) {
        isGpsProviderEnabled = GpsActivationHelper.isGpsEnabled(context)
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            safeStartLocationService(context, tripId)
        }
    }

    LaunchedEffect(tripId, entryMode) {
        navViewModel.initTrip(
            tripId = tripId,
            entryMode = entryMode,
            startCity = startingPointName,
            destCity = destinationName,
            meetingPointName = meetingPointName,
            initialStartCoords = initialStartCoords,
            initialDestCoords = initialDestCoords,
            initialRouteResult = initialRouteResult,
            currentUserId = currentUserId
        )
    }

    LaunchedEffect(gpsData) {
        isGpsProviderEnabled = GpsActivationHelper.isGpsEnabled(context)
        navViewModel.onGpsUpdated(gpsData)
    }

    // Re-fit camera ONLY once when route/phase initially loads in VIEW_FULL_ROUTE mode (never on zoom or rider polls)
    val routeFitSignature = "${tripId}_${uiState.tripPhase.name}_${uiState.activeRoute?.coordinates?.size ?: 0}"
    LaunchedEffect(routeFitSignature) {
        if (cameraMode == MapCameraMode.VIEW_FULL_ROUTE &&
            (uiState.activeRoute?.coordinates?.isNotEmpty() == true) &&
            routeFitSignature != lastAutoFittedSignature
        ) {
            lastAutoFittedSignature = routeFitSignature
            triggerFitCameraCounter++
        }
    }

    val mpState = uiState.meetingPointState
    val meetingPoint = mpState.meetingPoint

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
    ) {
        // 1. FULL SCREEN MAPLIBRE MAP
        MapLibreNavView(
            startCoords = uiState.startCoords,
            destCoords = uiState.destCoords,
            startName = uiState.startCity,
            destName = uiState.destCity,
            entryMode = uiState.entryMode,
            tripPhase = uiState.tripPhase,
            phase1RiderRoutes = uiState.phase1RiderRoutes,
            activeRouteGeometry = uiState.activeRoute?.coordinates ?: emptyList(),
            dimmedPhase2Geometry = if (uiState.entryMode == NavigationEntryMode.MEETING_POINT && uiState.tripPhase == TripPhase.TO_MEETING_POINT) {
                uiState.phase2Route?.coordinates ?: emptyList()
            } else emptyList(),
            meetingPoint = meetingPoint,
            currentGps = gpsData,
            riderProgressList = uiState.riderProgressList,
            cameraMode = cameraMode,
            triggerFitCounter = triggerFitCameraCounter,
            onCameraModeChange = { mode -> cameraMode = mode },
            onMapLongPress = { lat, lng -> navViewModel.onMapLongPressed(lat, lng) },
            onMarkerTapped = { title, snippet, tappedRiderId ->
                if (tappedRiderId != null && tappedRiderId > 0) {
                    val match = uiState.riderProgressList.firstOrNull { it.riderId == tappedRiderId }
                    if (match != null) {
                        selectedRiderProfile = match
                    } else {
                        showRiderProgressSheet = true
                    }
                } else if (title.contains("Meeting Point", ignoreCase = true) || title.contains("Rider", ignoreCase = true)) {
                    showRiderProgressSheet = true
                }
                tappedMarkerCallout = if (snippet.isNotBlank()) "$title — $snippet" else title
            },
            onMapReady = { mapboxMap -> activeMapInstance = mapboxMap }
        )

        // 2. TOP COLLAPSIBLE FLOATING APP BAR + MEETING POINT CARD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Surface(
                color = (if (isDark) DarkSurface else DeepNavy).copy(alpha = 0.94f),
                shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .animateContentSize(
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { topDragAccumulated = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                topDragAccumulated += dragAmount
                                if (topDragAccumulated < -36f && isTopPanelExpanded) {
                                    isTopPanelExpanded = false
                                    topDragAccumulated = 0f
                                } else if (topDragAccumulated > 36f && !isTopPanelExpanded) {
                                    isTopPanelExpanded = true
                                    topDragAccumulated = 0f
                                }
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = 14.dp,
                        vertical = if (isTopPanelExpanded) 10.dp else 6.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (isTopPanelExpanded) 8.dp else 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onExitNavigation,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.15f))
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit", tint = Color.White)
                            }

                            Column {
                                val titleText = when {
                                    uiState.entryMode == NavigationEntryMode.DIRECT_TRIP ->
                                        "Direct Trip: ${uiState.startCity} → ${uiState.destCity}"
                                    uiState.tripPhase == TripPhase.TO_MEETING_POINT && meetingPoint != null ->
                                        "Phase 1: Heading to ${meetingPoint.label}"
                                    uiState.tripPhase == TripPhase.TO_DESTINATION && meetingPoint != null ->
                                        "Phase 2: ${meetingPoint.label} → ${uiState.destCity}"
                                    else -> "${uiState.startCity} → ${uiState.destCity}"
                                }
                                Text(
                                    titleText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.clickable { navViewModel.toggleDebugOverlay() }
                                ) {
                                    Surface(
                                        color = if (gpsData.isGpsActive) Color(0xFF10B981) else Color(0xFFEF4444),
                                        shape = CircleShape
                                    ) {
                                        Box(modifier = Modifier.size(8.dp))
                                    }
                                    val riderCount = uiState.totalTrackedRiders
                                    Text(
                                        when {
                                            !hasPermission -> "GPS PERMISSION DENIED • Tap"
                                            !isGpsProviderEnabled && !gpsData.isGpsActive -> "GPS DISABLED • Enable"
                                            uiState.isAuthError -> "SESSION EXPIRED • $riderCount Riders"
                                            uiState.isSyncOffline -> "RECONNECTING • $riderCount Riders"
                                            !gpsData.isGpsActive -> "SEARCHING GPS • $riderCount Riders"
                                            else -> "LIVE GPS • $riderCount Riders"
                                        },
                                        fontSize = 11.sp,
                                        color = when {
                                            !hasPermission || !isGpsProviderEnabled || uiState.isAuthError -> Color(0xFFFCA5A5)
                                            uiState.isSyncOffline -> Color(0xFFFBBF24)
                                            gpsData.isGpsActive -> Cyan
                                            else -> Color(0xFFFCA5A5)
                                        },
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            when {
                                                !hasPermission -> permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                                !isGpsProviderEnabled && !gpsData.isGpsActive -> {
                                                    try {
                                                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                                    } catch (_: Throwable) {}
                                                }
                                                else -> navViewModel.toggleDebugOverlay()
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (isSharingActive) {
                                    navViewModel.setSharingActive(false)
                                    val stopIntent = Intent(context, RiderLocationService::class.java).apply {
                                        action = RiderLocationService.ACTION_STOP_SERVICE
                                    }
                                    context.startService(stopIntent)
                                    isSharingActive = false
                                } else {
                                    navViewModel.setSharingActive(true)
                                    safeStartLocationService(context, tripId)
                                    isSharingActive = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSharingActive) Color(0xFFDC2626) else Color(0xFF10B981)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                if (isSharingActive) Icons.Default.LocationOff else Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isSharingActive) "Stop" else "Share", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // COLLAPSIBLE DETAILS SECTION (Swipe up to collapse, swipe down to expand)
                    AnimatedVisibility(
                        visible = isTopPanelExpanded,
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // MEETING POINT BAR (Only in MEETING_POINT mode)
                            if (uiState.entryMode == NavigationEntryMode.MEETING_POINT) {
                                MeetingPointTopCard(
                                    meetingPoint = meetingPoint,
                                    tripPhase = uiState.tripPhase,
                                    isComputingConvergence = mpState.isComputingConvergence,
                                    noNaturalMergeMessage = mpState.noNaturalMergeMessage,
                                    isMoveMode = mpState.isMoveModeActive,
                                    isReverseGeocoding = mpState.isReverseGeocoding,
                                    isSaving = mpState.isSaving,
                                    canModify = uiState.canModifyMeetingPoint,
                                    hasAccepted = uiState.hasCurrentUserAcceptedMp,
                                    onOpenPicker = { navViewModel.openPickerSheet() },
                                    onAccept = { navViewModel.respondToMeetingPoint(true) },
                                    onReject = { navViewModel.respondToMeetingPoint(false) },
                                    onEdit = { navViewModel.openEditLabelDialog() },
                                    onToggleMove = { navViewModel.toggleMoveMode() },
                                    onClear = { navViewModel.requestClearMeetingPoint() },
                                    onRecompute = { navViewModel.computeConvergenceMeetingPoint() }
                                )
                            }

                            // Optional Live Debug Overlay (tap "LIVE GPS • N Riders" to toggle)
                            if (uiState.showDebugOverlay) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            "DEBUG: tripId=$tripId | tracked=${uiState.riderProgressList.size} | group=${uiState.connectedRiderCount} | phase=${uiState.tripPhase}",
                                            color = Cyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        uiState.riderProgressList.forEach { r ->
                                            val distStr = if (r.distanceToMeetingPoint > 1000) String.format("%.1f km", r.distanceToMeetingPoint / 1000.0) else "${r.distanceToMeetingPoint.toInt()} m"
                                            Text(
                                                "• ${r.name}: ${r.state.name} • ${r.lastUpdate} • $distStr",
                                                color = Color.White,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }

                            tappedMarkerCallout?.let { callout ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(callout, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Close",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp).clickable { tappedMarkerCallout = null }
                                    )
                                }
                            }

                            mpState.error?.let { err ->
                                Text(err, color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            uiState.syncErrorMessage?.let { syncErr ->
                                Surface(
                                    color = if (uiState.isAuthError) Color(0xFF991B1B).copy(alpha = 0.85f) else Color(0xFF78350F).copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.isAuthError) Icons.Default.Lock else Icons.Default.WifiOff,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(syncErr, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            uiState.statusBannerMessage?.let { msg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Cyan.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(msg, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = Cyan,
                                        modifier = Modifier.size(16.dp).clickable { navViewModel.dismissBanner() }
                                    )
                                }
                            }
                        }
                    }

                    // Drag Handle + Expand/Collapse Indicator
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isTopPanelExpanded = !isTopPanelExpanded }
                            .padding(top = 2.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = if (isTopPanelExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isTopPanelExpanded) "Collapse panel" else "Expand panel",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 3. MAP CONTROLS (RIGHT SIDE)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NavMapButton(
                icon = if (cameraMode == MapCameraMode.FOLLOW_RIDER) Icons.Default.GpsFixed else Icons.Default.GpsNotFixed,
                description = "Current GPS Location",
                tint = if (cameraMode == MapCameraMode.FOLLOW_RIDER) Cyan else Color.White
            ) {
                cameraMode = MapCameraMode.FOLLOW_RIDER
                if (gpsData.latitude != 0.0) {
                    val map = activeMapInstance
                    val desiredZoom = if (map != null && map.cameraPosition.zoom >= 12.5) map.cameraPosition.zoom else 15.5
                    map?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(gpsData.latitude, gpsData.longitude), desiredZoom),
                        300
                    )
                }
            }
            NavMapButton(icon = Icons.Default.Add, description = "Zoom In") {
                activeMapInstance?.let { map ->
                    val targetZoom = (map.cameraPosition.zoom + 1.0).coerceAtMost(20.0)
                    map.animateCamera(CameraUpdateFactory.zoomTo(targetZoom), 220)
                }
            }
            NavMapButton(icon = Icons.Default.Remove, description = "Zoom Out") {
                activeMapInstance?.let { map ->
                    val targetZoom = (map.cameraPosition.zoom - 1.0).coerceAtLeast(3.0)
                    map.animateCamera(CameraUpdateFactory.zoomTo(targetZoom), 220)
                }
            }
            NavMapButton(
                icon = Icons.Default.Explore,
                description = "Map Orientation Control",
                tint = Cyan
            ) {
                activeMapInstance?.let { map ->
                    val pos = map.cameraPosition
                    val resetToNorth = abs(pos.bearing) > 5.0 || pos.tilt > 5.0
                    val nextBearing = if (resetToNorth) 0.0 else gpsData.bearing.toDouble()
                    val nextTilt = if (resetToNorth) 0.0 else 38.0
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(
                            CameraPosition.Builder(pos)
                                .bearing(nextBearing)
                                .tilt(nextTilt)
                                .build()
                        ),
                        300
                    )
                }
            }
            NavMapButton(
                icon = Icons.Default.Map,
                description = "Fit Full Route",
                tint = if (cameraMode == MapCameraMode.VIEW_FULL_ROUTE) Cyan else Color.White
            ) {
                cameraMode = MapCameraMode.VIEW_FULL_ROUTE
                triggerFitCameraCounter++
            }
        }

        selectedRiderProfile?.let { rider ->
            AlertDialog(
                onDismissRequest = { selectedRiderProfile = null },
                containerColor = Color(0xFF0F172A),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        com.example.routemate.components.RiderAvatar(
                            name = rider.name,
                            avatarUrl = rider.avatarUrl,
                            size = 48.dp,
                            borderColor = Cyan
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = rider.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                if (rider.isVerified) {
                                    Icon(
                                        Icons.Default.Verified,
                                        contentDescription = "Verified Rider",
                                        tint = Cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = rider.membershipStatus,
                                color = Cyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val bikeLabel = buildString {
                            append(rider.motorcycle?.takeIf { it.isNotBlank() } ?: "Motorcycle not specified")
                            if (rider.motorcycleCc != null && rider.motorcycleCc > 0) {
                                append(" (${rider.motorcycleCc}cc)")
                            }
                        }
                        Text("Motorcycle: $bikeLabel", color = Color(0xFFE2E8F0), fontSize = 13.sp)
                        if (!rider.cityState.isNullOrBlank()) {
                            Text("Location: ${rider.cityState}", color = Color(0xFF94A3B8), fontSize = 13.sp)
                        }
                        Text("Speed: ${rider.speed.toInt()} km/h", color = Color(0xFFE2E8F0), fontSize = 13.sp)
                        Text(
                            text = if (rider.isOnline) "GPS Status: Live" else "GPS Status: Offline / Stale",
                            color = if (rider.isOnline) Color(0xFF34D399) else Color(0xFFFBBF24),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Last Update: ${rider.lastUpdate}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { selectedRiderProfile = null }) {
                        Text("Close", color = Cyan, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        // 4. LOADING & ERROR OVERLAY
        if (uiState.isLoadingRoute || uiState.isTransitioningPhase) {
            Surface(
                color = Color.Black.copy(alpha = 0.82f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Cyan),
                modifier = Modifier.align(Alignment.Center).padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = Cyan, modifier = Modifier.size(24.dp))
                    Text(
                        if (uiState.isTransitioningPhase) "Starting Phase 2 route to ${uiState.destCity}..."
                        else "Calculating road route...",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (uiState.routeError != null && !uiState.isLoadingRoute && !uiState.isTransitioningPhase) {
            Surface(
                color = Color(0xFF7F1D1D).copy(alpha = 0.95f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 110.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(
                            text = uiState.routeError ?: "Route calculation failed.",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = { navViewModel.refreshActiveRoute() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 5. BOTTOM NAVIGATION FLOATING HUD
        Surface(
            color = (if (isDark) DarkSurface else DeepNavy).copy(alpha = 0.95f),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeRoute = uiState.activeRoute
                val nextStep = activeRoute?.steps?.firstOrNull()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(Cyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                nextStep?.modifier?.contains("left") == true -> Icons.AutoMirrored.Filled.ArrowBack
                                nextStep?.modifier?.contains("right") == true -> Icons.AutoMirrored.Filled.ArrowForward
                                else -> Icons.Default.Navigation
                            },
                            contentDescription = null,
                            tint = DeepNavy,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            nextStep?.instruction ?: if (uiState.entryMode == NavigationEntryMode.MEETING_POINT &&
                                uiState.tripPhase == TripPhase.TO_MEETING_POINT && meetingPoint != null
                            ) {
                                "Phase 1: Head to ${meetingPoint.label}"
                            } else {
                                "Follow route to ${uiState.destCity}"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (nextStep != null) "In ${String.format("%.1f", nextStep.distanceMeters / 1000.0)} km" else "Live road guidance",
                            fontSize = 11.sp,
                            color = Cyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF1E3A8A).copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Cyan.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(String.format("%.0f", gpsData.speedKmh), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Cyan)
                            Text("KM/H", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("DISTANCE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text(
                            if (activeRoute != null) "${String.format("%.1f", activeRoute.distanceKm)} km" else "-- km",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("EST. TIME", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        val totalMins = (activeRoute?.durationMinutes ?: 0.0).toInt()
                        Text(
                            if (totalMins > 0) "${totalMins / 60}h ${totalMins % 60}m" else "--",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Cyan.copy(alpha = 0.4f)),
                        modifier = Modifier.clickable { showRiderProgressSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = Cyan, modifier = Modifier.size(16.dp))
                            Text(
                                if (uiState.entryMode == NavigationEntryMode.DIRECT_TRIP) {
                                    "${uiState.totalTrackedRiders} Riders"
                                } else {
                                    "${uiState.arrivedCount}/${uiState.totalTrackedRiders} Arrived"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bottom Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.entryMode == NavigationEntryMode.MEETING_POINT &&
                        uiState.tripPhase != TripPhase.TO_DESTINATION &&
                        uiState.tripPhase != TripPhase.COMPLETED
                    ) {
                        Button(
                            onClick = { navViewModel.requestStartTripToDestination() },
                            enabled = uiState.canStartTripToDestination,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                disabledContainerColor = Color(0xFF334155)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (meetingPoint == null) "Set Meeting Point First" else "Start Trip to Destination",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    } else {
                        Surface(
                            color = Color(0xFF10B981).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (uiState.entryMode == NavigationEntryMode.DIRECT_TRIP) "Direct Trip to ${uiState.destCity}"
                                    else "Phase 2: En Route to ${uiState.destCity}",
                                    color = Color(0xFF10B981),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            navViewModel.setSharingActive(false)
                            try {
                                context.startService(
                                    Intent(context, RiderLocationService::class.java).apply {
                                        action = RiderLocationService.ACTION_STOP_SERVICE
                                    }
                                )
                            } catch (_: Throwable) {}
                            onExitNavigation()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(4.dp))
                        Text("End", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        }
    }

    // Search & Suggested Spots Bottom Sheet
    if (mpState.showPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { navViewModel.closePickerSheet() },
            containerColor = if (isDark) DarkSurface else Color.White
        ) {
            MeetingPointPickerSheet(
                searchQuery = mpState.searchQuery,
                isSearching = mpState.isSearching,
                searchResults = mpState.searchResults,
                suggestedSpots = mpState.suggestedSpots,
                onQueryChange = { navViewModel.updateSearchQuery(it) },
                onSelectSearchResult = { navViewModel.selectSearchResult(it) },
                onSelectSuggestedSpot = { navViewModel.selectSuggestedSpot(it) },
                onUseMapLongPress = {
                    navViewModel.closePickerSheet()
                    navViewModel.toggleMoveMode()
                }
            )
        }
    }

    // Live Rider Progress Bottom Sheet
    if (showRiderProgressSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRiderProgressSheet = false },
            containerColor = if (isDark) DarkSurface else Color.White
        ) {
            RiderProgressBottomSheet(
                meetingPoint = meetingPoint,
                riders = uiState.riderProgressList,
                entryMode = uiState.entryMode,
                tripPhase = uiState.tripPhase,
                canStartTripToDestination = uiState.canStartTripToDestination,
                onStartTripToDestination = {
                    showRiderProgressSheet = false
                    navViewModel.requestStartTripToDestination()
                }
            )
        }
    }

    // Edit Meeting Point Label Dialog
    if (mpState.showEditLabelDialog && meetingPoint != null) {
        var labelText by remember(meetingPoint.label) { mutableStateOf(meetingPoint.label) }
        AlertDialog(
            onDismissRequest = { navViewModel.closeEditLabelDialog() },
            title = { Text("Rename Meeting Point", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = labelText,
                    onValueChange = { labelText = it },
                    label = { Text("Place / Landmark Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = { Button(onClick = { navViewModel.renameMeetingPoint(labelText) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { navViewModel.closeEditLabelDialog() }) { Text("Cancel") } }
        )
    }

    // Clear Confirmation Dialog
    if (mpState.showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { navViewModel.dismissClearConfirmDialog() },
            title = { Text("Clear Meeting Point?", fontWeight = FontWeight.Bold) },
            text = { Text("This will remove '${meetingPoint?.label ?: "Meeting Point"}' for all riders on this trip. Continue?") },
            confirmButton = {
                Button(
                    onClick = { navViewModel.confirmClearMeetingPoint() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) { Text("Clear", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { navViewModel.dismissClearConfirmDialog() }) { Text("Keep") } }
        )
    }

    // Confirmation Dialog when starting Phase 2 before everyone has arrived
    if (mpState.showStartPhase2ConfirmDialog) {
        AlertDialog(
            onDismissRequest = { navViewModel.dismissStartPhase2ConfirmDialog() },
            title = { Text("Start Trip to Destination?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Not all riders have arrived (${uiState.arrivedCount}/${uiState.totalTrackedRiders} Arrived). Start Phase 2 to ${uiState.destCity} anyway?")
            },
            confirmButton = {
                Button(
                    onClick = { navViewModel.confirmStartPhase2Anyway() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) { Text("Start Phase 2", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { navViewModel.dismissStartPhase2ConfirmDialog() }) { Text("Wait") } }
        )
    }
}

@Composable
private fun MeetingPointTopCard(
    meetingPoint: MeetingPoint?,
    tripPhase: TripPhase,
    isComputingConvergence: Boolean,
    noNaturalMergeMessage: String?,
    isMoveMode: Boolean,
    isReverseGeocoding: Boolean,
    isSaving: Boolean,
    canModify: Boolean,
    hasAccepted: Boolean,
    onOpenPicker: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEdit: () -> Unit,
    onToggleMove: () -> Unit,
    onClear: () -> Unit,
    onRecompute: () -> Unit
) {
    Surface(
        color = Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            when {
                isMoveMode -> Color(0xFFF59E0B)
                meetingPoint?.status == MeetingPointStatus.CONFIRMED -> Color(0xFF10B981)
                meetingPoint != null -> Color(0xFFF59E0B)
                else -> Cyan.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (meetingPoint == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = canModify) { onOpenPicker() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AddLocationAlt, contentDescription = null, tint = Cyan, modifier = Modifier.size(18.dp))
                    Text(
                        when {
                            isComputingConvergence -> "Finding route convergence point..."
                            isReverseGeocoding -> "Looking up address..."
                            noNaturalMergeMessage != null -> noNaturalMergeMessage
                            else -> "Set Meeting Point (Search or Long-Press Map)"
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text("SET", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        } else {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Place, contentDescription = null, tint = Cyan, modifier = Modifier.size(18.dp))
                        Text(
                            meetingPoint.label,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val isConfirmed = meetingPoint.status == MeetingPointStatus.CONFIRMED
                    Surface(
                        color = (if (isConfirmed) Color(0xFF10B981) else Color(0xFFF59E0B)).copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (isConfirmed) Color(0xFF10B981) else Color(0xFFF59E0B))
                    ) {
                        Text(
                            if (isConfirmed) "Confirmed" else "Pending",
                            color = if (isConfirmed) Color(0xFF34D399) else Color(0xFFFBBF24),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (canModify) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (meetingPoint.status == MeetingPointStatus.PENDING) {
                            if (!hasAccepted) {
                                SmallChipAction(Icons.Default.Check, if (isSaving) "..." else "Accept", Color(0xFF10B981), onClick = onAccept)
                                SmallChipAction(Icons.Default.Close, "Reject", Color(0xFFFCA5A5), onClick = onReject)
                            } else {
                                Text("Accepted • Waiting partner", color = Color(0xFFFBBF24), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        SmallChipAction(Icons.Default.Search, "Pick", onClick = onOpenPicker)
                        SmallChipAction(Icons.Default.Edit, "Edit", onClick = onEdit)
                        SmallChipAction(Icons.Default.OpenWith, if (isMoveMode) "Tap Map" else "Move", highlighted = isMoveMode, onClick = onToggleMove)
                        SmallChipAction(Icons.Default.AutoAwesome, "Auto", tint = Cyan, onClick = onRecompute)
                        SmallChipAction(Icons.Default.DeleteOutline, "Clear", Color(0xFFFCA5A5), onClick = onClear)
                    }
                } else if (tripPhase == TripPhase.TO_DESTINATION) {
                    Text("Locked • Phase 2 active to destination", color = Color(0xFF94A3B8), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun SmallChipAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) Color(0xFFF59E0B).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(12.dp))
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MeetingPointPickerSheet(
    searchQuery: String,
    isSearching: Boolean,
    searchResults: List<GeocodingResultDto>,
    suggestedSpots: List<SuggestedSpot>,
    onQueryChange: (String) -> Unit,
    onSelectSearchResult: (GeocodingResultDto) -> Unit,
    onSelectSuggestedSpot: (SuggestedSpot) -> Unit,
    onUseMapLongPress: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Set Meeting Point", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            TextButton(onClick = onUseMapLongPress) {
                Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Drop Pin on Map", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onQueryChange,
            placeholder = { Text("Search landmark, town, or fuel station") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (isSearching) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (searchResults.isNotEmpty()) {
                item { Text("Search Results", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray) }
                items(searchResults) { item ->
                    ListItem(
                        headlineContent = { Text(item.displayName.substringBefore(","), fontWeight = FontWeight.Bold) },
                        supportingContent = { Text(item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Default.Place, contentDescription = null, tint = Cyan) },
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelectSearchResult(item) }
                    )
                }
            }
            if (suggestedSpots.isNotEmpty()) {
                item { Text("Suggested Spots Along Route", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray) }
                items(suggestedSpots) { spot ->
                    ListItem(
                        headlineContent = { Text(spot.label, fontWeight = FontWeight.Bold) },
                        supportingContent = { Text(spot.subtitle) },
                        leadingContent = { Icon(Icons.Default.Route, contentDescription = null, tint = Color(0xFF10B981)) },
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelectSuggestedSpot(spot) }
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun RiderProgressBottomSheet(
    meetingPoint: MeetingPoint?,
    riders: List<RiderProgress>,
    entryMode: NavigationEntryMode,
    tripPhase: TripPhase,
    canStartTripToDestination: Boolean,
    onStartTripToDestination: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            if (entryMode == NavigationEntryMode.MEETING_POINT && meetingPoint != null) {
                "Riders → ${meetingPoint.label}"
            } else {
                "Connected Riders (${riders.size})"
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold
        )

        if (riders.isEmpty()) {
            Text("Waiting for live GPS updates from riders...", color = Color.Gray, fontSize = 13.sp)
        } else {
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(riders, key = { it.riderId }) { rider ->
                    val arrived = rider.state == RiderMeetingState.ARRIVED
                    val offline = rider.state == RiderMeetingState.OFFLINE
                    val distFormatted = if (rider.distanceToMeetingPoint < 1000.0) {
                        "${rider.distanceToMeetingPoint.toInt()} m"
                    } else {
                        "${String.format("%.1f", rider.distanceToMeetingPoint / 1000.0)} km"
                    }
                    val etaFormatted = if (arrived) "Arrived" else "${rider.etaToMeetingPoint.toInt().coerceAtLeast(1)} min"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            offline -> Color.Gray.copy(alpha = 0.14f)
                            arrived -> Color(0xFF10B981).copy(alpha = 0.12f)
                            else -> Color.Gray.copy(alpha = 0.1f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                offline -> Color.Gray
                                arrived -> Color(0xFF10B981)
                                else -> Color.Gray.copy(alpha = 0.3f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (rider.isCurrentUser) "${rider.name} (You)" else rider.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    when {
                                        offline -> "Offline • Last update ${rider.lastUpdate}"
                                        entryMode == NavigationEntryMode.DIRECT_TRIP -> "En route • ${rider.speed.toInt()} km/h"
                                        arrived -> "Arrived at Meeting Point ($distFormatted)"
                                        else -> "Heading • $distFormatted • ETA $etaFormatted"
                                    },
                                    fontSize = 12.sp,
                                    color = if (arrived) Color(0xFF059669) else Color.Gray
                                )
                            }

                            Surface(
                                color = when {
                                    offline -> Color(0xFF64748B)
                                    arrived -> Color(0xFF10B981)
                                    else -> Color(0xFFF59E0B)
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    when {
                                        offline -> "Offline"
                                        arrived -> "Arrived"
                                        else -> "Heading"
                                    },
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (entryMode == NavigationEntryMode.MEETING_POINT &&
            tripPhase != TripPhase.TO_DESTINATION &&
            tripPhase != TripPhase.COMPLETED
        ) {
            Button(
                onClick = onStartTripToDestination,
                enabled = canStartTripToDestination,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Trip to Destination", fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun NavMapButton(icon: ImageVector, description: String, tint: Color = Color.White, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF101D40).copy(alpha = 0.9f),
        border = BorderStroke(1.dp, Cyan.copy(alpha = 0.5f)),
        shadowElevation = 4.dp,
        modifier = Modifier.size(42.dp).clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

private const val SRC_ALT_ROUTE = "nav-alt-route-source"
private const val LYR_ALT_CASING = "nav-alt-route-casing"
private const val LYR_ALT_LINE = "nav-alt-route-layer"

private const val SRC_MAIN_ROUTE = "nav-main-route-source"
private const val LYR_MAIN_CASING = "nav-main-route-casing"
private const val LYR_MAIN_LINE = "nav-main-route-layer"

private const val SRC_COMPLETED_ROUTE = "nav-completed-route-source"
private const val LYR_COMPLETED_LINE = "nav-completed-route-layer"

private const val SRC_TRAVELLED_SEG = "nav-travelled-seg-source"
private const val LYR_TRAVELLED_LINE = "nav-travelled-seg-layer"

private const val SRC_WAYPOINTS = "nav-waypoints-source"
private const val LYR_WAYPOINTS = "nav-waypoints-layer"

private const val SRC_PARTNER_RIDERS = "nav-partners-source"
private const val LYR_PARTNER_RIDERS = "nav-partners-layer"

private const val SRC_SELF_RIDER = "nav-self-rider-source"
private const val LYR_SELF_RIDER = "nav-self-rider-layer"

@Composable
private fun MapLibreNavView(
    startCoords: CoordinatesDto?,
    destCoords: CoordinatesDto?,
    startName: String,
    destName: String,
    entryMode: NavigationEntryMode,
    tripPhase: TripPhase,
    phase1RiderRoutes: List<RiderPhase1Route>,
    activeRouteGeometry: List<List<Double>>,
    dimmedPhase2Geometry: List<List<Double>>,
    meetingPoint: MeetingPoint?,
    currentGps: RiderGpsData,
    riderProgressList: List<RiderProgress>,
    cameraMode: MapCameraMode,
    triggerFitCounter: Int,
    onCameraModeChange: (MapCameraMode) -> Unit,
    onMapLongPress: (Double, Double) -> Unit,
    onMarkerTapped: (String, String, Int?) -> Unit,
    onMapReady: (MapLibreMap) -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var maplibreMapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var lastHandledFitCounter by remember { mutableIntStateOf(0) }
    var mapCameraBearing by remember { mutableFloatStateOf(0f) }

    // Stable icon signature cache so style.addImage only reloads when avatar/online/color changes
    val imageSignatureCache = remember { mutableMapOf<String, String>() }
    // Cached downloaded rider avatar Bitmaps keyed by riderId
    val loadedAvatars = remember { mutableStateMapOf<Int, android.graphics.Bitmap>() }
    val loadedAvatarUrls = remember { mutableMapOf<Int, String>() }
    // Smoothed rider coordinates per key ("self" or "rider_<id>")
    val displayedPositions = remember { mutableMapOf<String, LatLng>() }
    val latestLongPress by rememberUpdatedState(onMapLongPress)
    val latestMarkerTap by rememberUpdatedState(onMarkerTapped)

    // Asynchronously fetch & cache rider profile pictures via Coil (never blocking UI thread)
    LaunchedEffect(riderProgressList) {
        val loader = coil.ImageLoader(context)
        riderProgressList.forEach { r ->
            val raw = r.avatarUrl?.trim()
            if (!raw.isNullOrBlank() && !raw.startsWith("ic_avatar_")) {
                val resolved = com.example.routemate.data.remote.RetrofitClient.resolveMediaUrl(raw)
                if (!resolved.isNullOrBlank() && loadedAvatarUrls[r.riderId] != resolved) {
                    loadedAvatarUrls[r.riderId] = resolved
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        try {
                            val req = coil.request.ImageRequest.Builder(context)
                                .data(resolved)
                                .allowHardware(false)
                                .size(128)
                                .memoryCachePolicy(coil.request.CachePolicy.ENABLED)
                                .diskCachePolicy(coil.request.CachePolicy.ENABLED)
                                .build()
                            val res = loader.execute(req)
                            val bmp = (res.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                            if (bmp != null) {
                                loadedAvatars[r.riderId] = bmp
                            }
                        } catch (_: Throwable) {
                            // Keep clean initials fallback on failure
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            try { mapView.onDestroy() } catch (_: Throwable) {}
        }
    }

    // Update routes, waypoints & camera immediately when route/phase/camera changes
    LaunchedEffect(
        loadedStyle,
        phase1RiderRoutes,
        activeRouteGeometry,
        dimmedPhase2Geometry,
        meetingPoint,
        currentGps,
        cameraMode,
        triggerFitCounter,
        tripPhase,
        entryMode
    ) {
        val style = loadedStyle
        val map = maplibreMapInstance
        if (style != null && map != null) {
            val shouldForceFit = (triggerFitCounter != lastHandledFitCounter)
            if (shouldForceFit) lastHandledFitCounter = triggerFitCounter
            ensureNavStyleLayers(style)
            updateRouteAndWaypointLayers(
                mapboxMap = map,
                mapView = mapView,
                style = style,
                entryMode = entryMode,
                tripPhase = tripPhase,
                phase1RiderRoutes = phase1RiderRoutes,
                activeRouteGeometry = activeRouteGeometry,
                dimmedPhase2Geometry = dimmedPhase2Geometry,
                meetingPoint = meetingPoint,
                startCoords = startCoords,
                destCoords = destCoords,
                startName = startName,
                destName = destName,
                riderProgressList = riderProgressList,
                currentGps = currentGps,
                cameraMode = cameraMode,
                forceFit = shouldForceFit,
                imageSignatureCache = imageSignatureCache
            )
        }
    }

    // Smoothly interpolate all circular rider avatar markers across 3-second polls & GPS movements
    LaunchedEffect(loadedStyle, riderProgressList, currentGps, loadedAvatars.size) {
        val style = loadedStyle ?: return@LaunchedEffect
        val map = maplibreMapInstance ?: return@LaunchedEffect
        ensureNavStyleLayers(style)

        val targets = mutableMapOf<String, LatLng>()
        if (currentGps.latitude != 0.0 && currentGps.longitude != 0.0) {
            targets["self"] = LatLng(currentGps.latitude, currentGps.longitude)
        }
        riderProgressList
            .filter { !it.isCurrentUser && it.lat != 0.0 && it.lng != 0.0 }
            .forEach { r ->
                targets["rider_${r.riderId}"] = LatLng(r.lat, r.lng)
            }

        val starts = mutableMapOf<String, LatLng>()
        var needsInterpolation = false
        for ((key, tgt) in targets) {
            val prev = displayedPositions[key]
            if (prev == null) {
                starts[key] = tgt
                displayedPositions[key] = tgt
            } else {
                val movedMeters = RouteConvergenceEngine.haversineMeters(
                    prev.latitude, prev.longitude, tgt.latitude, tgt.longitude
                )
                if (movedMeters in 0.5..2000.0) {
                    starts[key] = prev
                    needsInterpolation = true
                } else {
                    starts[key] = tgt
                    displayedPositions[key] = tgt
                }
            }
        }
        // Prune disconnected riders
        displayedPositions.keys.retainAll(targets.keys)

        val currentBearing = map.cameraPosition.bearing.toFloat()
        if (!needsInterpolation) {
            updateRiderSymbolLayers(
                style = style,
                riderProgressList = riderProgressList,
                currentGps = currentGps,
                displayedPositions = displayedPositions,
                loadedAvatars = loadedAvatars,
                imageSignatureCache = imageSignatureCache
            )
        } else {
            val steps = 10
            for (step in 1..steps) {
                if (!isActive) break
                val t = step.toDouble() / steps.toDouble()
                for ((key, tgt) in targets) {
                    val s = starts[key] ?: tgt
                    displayedPositions[key] = LatLng(
                        s.latitude + (tgt.latitude - s.latitude) * t,
                        s.longitude + (tgt.longitude - s.longitude) * t
                    )
                }
                updateRiderSymbolLayers(
                    style = style,
                    riderProgressList = riderProgressList,
                    currentGps = currentGps,
                    displayedPositions = displayedPositions,
                    loadedAvatars = loadedAvatars,
                    imageSignatureCache = imageSignatureCache
                )
                kotlinx.coroutines.delay(45L)
            }
        }
    }

    AndroidView(
        factory = {
            mapView.apply {
                onCreate(Bundle())

                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_POINTER_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }

                getMapAsync { mapboxMap ->
                    try {
                        maplibreMapInstance = mapboxMap
                        onMapReady(mapboxMap)
                        mapboxMap.uiSettings.apply {
                            isZoomGesturesEnabled = true
                            isScrollGesturesEnabled = true
                            isRotateGesturesEnabled = true
                            isTiltGesturesEnabled = true
                            isDoubleTapGesturesEnabled = true
                            isQuickZoomGesturesEnabled = true
                            isCompassEnabled = true
                            setCompassMargins(16, 260, 16, 16)
                            isAttributionEnabled = false
                            isLogoEnabled = false
                        }

                        mapboxMap.addOnCameraMoveStartedListener { reason ->
                            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                                onCameraModeChange(MapCameraMode.FREE_EXPLORE)
                            }
                        }

                        mapboxMap.addOnCameraMoveListener {
                            val b = mapboxMap.cameraPosition.bearing.toFloat()
                            if (abs(b - mapCameraBearing) >= 10f) {
                                mapCameraBearing = b
                            }
                        }

                        mapboxMap.addOnMapLongClickListener { latLng ->
                            latestLongPress(latLng.latitude, latLng.longitude)
                            true
                        }

                        mapboxMap.addOnMapClickListener { latLng ->
                            val screenPt = mapboxMap.projection.toScreenLocation(latLng)
                            val hit = mapboxMap.queryRenderedFeatures(
                                screenPt,
                                LYR_SELF_RIDER,
                                LYR_PARTNER_RIDERS,
                                LYR_WAYPOINTS
                            )
                            val feature = hit.firstOrNull()
                            if (feature != null) {
                                val title = feature.getStringProperty("title") ?: "Marker"
                                val snippet = feature.getStringProperty("snippet") ?: ""
                                val riderIdProp = if (feature.hasProperty("rider_id")) feature.getNumberProperty("rider_id")?.toInt() else null
                                latestMarkerTap(title, snippet, riderIdProp)
                                true
                            } else {
                                false
                            }
                        }

                        val initialCenter = if (startCoords != null && destCoords != null) {
                            LatLng((startCoords.lat + destCoords.lat) / 2.0, (startCoords.lon + destCoords.lon) / 2.0)
                        } else {
                            LatLng(20.5937, 78.9629)
                        }
                        mapboxMap.cameraPosition = CameraPosition.Builder()
                            .target(initialCenter)
                            .zoom(if (startCoords != null && destCoords != null) 6.5 else 5.0)
                            .build()

                        val cartoKey = BuildConfig.CARTO_API_KEY.trim()
                        val mapStyleUrl = if (cartoKey.isNotBlank() && cartoKey != "YOUR_CARTO_API_KEY") {
                            "https://basemaps.cartocdn.com/gl/voyager-gl-style/style.json?key=$cartoKey"
                        } else {
                            "https://basemaps.cartocdn.com/gl/voyager-gl-style/style.json"
                        }

                        mapboxMap.setStyle(Style.Builder().fromUri(mapStyleUrl)) { style ->
                            loadedStyle = style
                            imageSignatureCache.clear()
                            lastHandledFitCounter = triggerFitCounter
                            ensureNavStyleLayers(style)
                            updateRouteAndWaypointLayers(
                                mapboxMap = mapboxMap,
                                mapView = mapView,
                                style = style,
                                entryMode = entryMode,
                                tripPhase = tripPhase,
                                phase1RiderRoutes = phase1RiderRoutes,
                                activeRouteGeometry = activeRouteGeometry,
                                dimmedPhase2Geometry = dimmedPhase2Geometry,
                                meetingPoint = meetingPoint,
                                startCoords = startCoords,
                                destCoords = destCoords,
                                startName = startName,
                                destName = destName,
                                riderProgressList = riderProgressList,
                                currentGps = currentGps,
                                cameraMode = cameraMode,
                                forceFit = true,
                                imageSignatureCache = imageSignatureCache
                            )
                            updateRiderSymbolLayers(
                                style = style,
                                riderProgressList = riderProgressList,
                                currentGps = currentGps,
                                displayedPositions = displayedPositions,
                                loadedAvatars = loadedAvatars,
                                imageSignatureCache = imageSignatureCache
                            )
                        }
                    } catch (e: Throwable) {
                        Log.e("MapLibreNavView", "Initialization error: ${e.message}", e)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Ensures all route LineLayers and rider/waypoint SymbolLayers exist on the Style in deterministic z-order:
 * Routes at bottom -> Waypoints -> Partner 3D Motorcycles -> Current User 3D Motorcycle at top.
 * Every SymbolLayer has iconAllowOverlap=true, iconIgnorePlacement=true, and minZoom=0..maxZoom=24
 * so markers never vanish during zoom, tilt, or rotation.
 */
private fun ensureNavStyleLayers(style: Style) {
    try {
        fun ensureGeoSource(id: String) {
            if (style.getSourceAs<GeoJsonSource>(id) == null) {
                style.addSource(GeoJsonSource(id, FeatureCollection.fromFeatures(emptyList())))
            }
        }

        fun ensureLineLayer(id: String, sourceId: String, colorHex: String, width: Float) {
            if (style.getLayer(id) == null) {
                style.addLayer(
                    LineLayer(id, sourceId).apply {
                        setProperties(
                            PropertyFactory.lineColor(android.graphics.Color.parseColor(colorHex)),
                            PropertyFactory.lineWidth(width),
                            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                        )
                    }
                )
            }
        }

        fun ensureSymbolLayer(id: String, sourceId: String, iconOffsetY: Float) {
            if (style.getLayer(id) == null) {
                style.addLayer(
                    SymbolLayer(id, sourceId).apply {
                        minZoom = 0f
                        maxZoom = 24f
                        setProperties(
                            PropertyFactory.iconImage(Expression.get("icon_id")),
                            PropertyFactory.iconAllowOverlap(true),
                            PropertyFactory.iconIgnorePlacement(true),
                            PropertyFactory.iconOptional(false),
                            PropertyFactory.iconSize(1.0f),
                            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                            PropertyFactory.iconOffset(arrayOf(0f, iconOffsetY)),
                            PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
                            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT)
                        )
                    }
                )
            }
        }

        listOf(
            SRC_ALT_ROUTE, SRC_MAIN_ROUTE, SRC_COMPLETED_ROUTE, SRC_TRAVELLED_SEG,
            SRC_WAYPOINTS, SRC_PARTNER_RIDERS, SRC_SELF_RIDER
        ).forEach { ensureGeoSource(it) }

        // Route colours:
        // Alternative route: Soft Slate Blue (#8493A8) with subtle dark navy outline (#0B1E3D)
        ensureLineLayer(LYR_ALT_CASING, SRC_ALT_ROUTE, "#0B1E3D", 7.5f)
        ensureLineLayer(LYR_ALT_LINE, SRC_ALT_ROUTE, "#8493A8", 4.5f)

        // Main planned route: Deep Royal Blue (#2563EB) with subtle dark navy outline (#0B1E3D)
        ensureLineLayer(LYR_MAIN_CASING, SRC_MAIN_ROUTE, "#0B1E3D", 10.0f)
        ensureLineLayer(LYR_MAIN_LINE, SRC_MAIN_ROUTE, "#2563EB", 6.0f)

        // Completed route: Muted Teal (#0F9D8A)
        ensureLineLayer(LYR_COMPLETED_LINE, SRC_COMPLETED_ROUTE, "#0F9D8A", 6.0f)

        // Current travelled segment: Bright Cyan (#22C7D9)
        ensureLineLayer(LYR_TRAVELLED_LINE, SRC_TRAVELLED_SEG, "#22C7D9", 6.5f)

        // SymbolLayers placed strictly ABOVE all route LineLayers
        ensureSymbolLayer(LYR_WAYPOINTS, SRC_WAYPOINTS, -18f)
        ensureSymbolLayer(LYR_PARTNER_RIDERS, SRC_PARTNER_RIDERS, -18f)
        ensureSymbolLayer(LYR_SELF_RIDER, SRC_SELF_RIDER, -18f)
    } catch (e: Throwable) {
        Log.e("MapLibreNavView", "ensureNavStyleLayers error: ${e.message}", e)
    }
}

private fun buildMultiLineFeatureCollection(lines: List<List<List<Double>>>): FeatureCollection {
    val features = lines.mapNotNull { coords ->
        val pts = coords.mapNotNull { if (it.size >= 2) Point.fromLngLat(it[0], it[1]) else null }
        if (pts.size >= 2) Feature.fromGeometry(LineString.fromLngLats(pts)) else null
    }
    return FeatureCollection.fromFeatures(features)
}

private fun splitRouteByProgress(
    coords: List<List<Double>>,
    gps: RiderGpsData
): Triple<List<List<Double>>, List<List<Double>>, List<List<Double>>> {
    if (coords.size < 2 || !gps.isGpsActive || gps.latitude == 0.0 || gps.longitude == 0.0) {
        return Triple(emptyList(), emptyList(), coords)
    }

    var bestIdx = 0
    var bestDist = Double.MAX_VALUE
    for (i in coords.indices) {
        val c = coords[i]
        if (c.size < 2) continue
        val d = RouteConvergenceEngine.haversineMeters(gps.latitude, gps.longitude, c[1], c[0])
        if (d < bestDist) {
            bestDist = d
            bestIdx = i
        }
    }

    // Only split if rider is actually along the planned route (within 2.5 km) and past the start
    if (bestDist > 2500.0 || bestIdx <= 1) {
        return Triple(emptyList(), emptyList(), coords)
    }

    val segStart = (bestIdx - 4).coerceAtLeast(0)
    val segEnd = (bestIdx + 4).coerceAtMost(coords.lastIndex)

    val completed = if (segStart >= 1) coords.subList(0, segStart + 1) else emptyList()
    val travelledSeg = coords.subList(segStart, segEnd + 1)
    val plannedRemaining = if (segEnd < coords.lastIndex) coords.subList(segEnd, coords.size) else emptyList()

    return Triple(completed, travelledSeg, plannedRemaining)
}

private fun updateRouteAndWaypointLayers(
    mapboxMap: MapLibreMap,
    mapView: MapView,
    style: Style,
    entryMode: NavigationEntryMode,
    tripPhase: TripPhase,
    phase1RiderRoutes: List<RiderPhase1Route>,
    activeRouteGeometry: List<List<Double>>,
    dimmedPhase2Geometry: List<List<Double>>,
    meetingPoint: MeetingPoint?,
    startCoords: CoordinatesDto?,
    destCoords: CoordinatesDto?,
    startName: String,
    destName: String,
    riderProgressList: List<RiderProgress>,
    currentGps: RiderGpsData,
    cameraMode: MapCameraMode,
    forceFit: Boolean,
    imageSignatureCache: MutableMap<String, String>
) {
    try {
        val pointsToFrame = mutableListOf<LatLng>()

        // 1. Alternative / Secondary routes (Soft Slate Blue #8493A8)
        val altLines = mutableListOf<List<List<Double>>>()
        if (dimmedPhase2Geometry.size >= 2) {
            altLines.add(dimmedPhase2Geometry)
            dimmedPhase2Geometry.forEach { if (it.size >= 2) pointsToFrame.add(LatLng(it[1], it[0])) }
        }

        val currentUserRouteCoords: List<List<Double>>
        if (entryMode == NavigationEntryMode.MEETING_POINT &&
            tripPhase == TripPhase.TO_MEETING_POINT &&
            phase1RiderRoutes.isNotEmpty()
        ) {
            val myRiderId = riderProgressList.firstOrNull { it.isCurrentUser }?.riderId
            val primaryP1 = phase1RiderRoutes.firstOrNull { it.riderId == myRiderId } ?: phase1RiderRoutes.first()
            currentUserRouteCoords = primaryP1.coordinates
            phase1RiderRoutes.filter { it !== primaryP1 }.forEach { other ->
                if (other.coordinates.size >= 2) {
                    altLines.add(other.coordinates)
                    other.coordinates.forEach { if (it.size >= 2) pointsToFrame.add(LatLng(it[1], it[0])) }
                }
            }
        } else {
            currentUserRouteCoords = activeRouteGeometry
        }

        currentUserRouteCoords.forEach { if (it.size >= 2) pointsToFrame.add(LatLng(it[1], it[0])) }

        val (completedPts, travelledSegPts, remainingPlannedPts) = splitRouteByProgress(currentUserRouteCoords, currentGps)

        style.getSourceAs<GeoJsonSource>(SRC_ALT_ROUTE)?.setGeoJson(buildMultiLineFeatureCollection(altLines))
        style.getSourceAs<GeoJsonSource>(SRC_MAIN_ROUTE)?.setGeoJson(buildMultiLineFeatureCollection(listOf(remainingPlannedPts)))
        style.getSourceAs<GeoJsonSource>(SRC_COMPLETED_ROUTE)?.setGeoJson(buildMultiLineFeatureCollection(listOf(completedPts)))
        style.getSourceAs<GeoJsonSource>(SRC_TRAVELLED_SEG)?.setGeoJson(buildMultiLineFeatureCollection(listOf(travelledSegPts)))

        // 2. Waypoint SymbolLayer Features (Start, Meeting Point, Destination)
        val waypointFeatures = mutableListOf<Feature>()
        val effStart = startCoords ?: DynamicRoutingEngine.getQuickCoords(startName)
        val effDest = destCoords ?: DynamicRoutingEngine.getQuickCoords(destName)

        effStart?.let {
            if (it.lat != 0.0 && it.lon != 0.0) {
                val nearUser = currentGps.latitude != 0.0 &&
                    RouteConvergenceEngine.haversineMeters(it.lat, it.lon, currentGps.latitude, currentGps.longitude) < 80.0
                if (!nearUser) {
                    val sig = "start_$startName"
                    if (imageSignatureCache["wp_start"] != sig) {
                        style.addImage("wp_start", MotorcycleMarkerHelper.getStartMarkerBitmap(startName))
                        imageSignatureCache["wp_start"] = sig
                    }
                    waypointFeatures.add(
                        Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply {
                            addStringProperty("icon_id", "wp_start")
                            addStringProperty("title", "Start: $startName")
                            addStringProperty("snippet", "")
                        }
                    )
                }
                pointsToFrame.add(LatLng(it.lat, it.lon))
            }
        }

        if (entryMode == NavigationEntryMode.MEETING_POINT && meetingPoint != null) {
            val mpNearUser = currentGps.latitude != 0.0 &&
                RouteConvergenceEngine.haversineMeters(meetingPoint.lat, meetingPoint.lng, currentGps.latitude, currentGps.longitude) < 60.0
            val mpLat = if (mpNearUser) meetingPoint.lat + 0.00035 else meetingPoint.lat
            val mpLng = if (mpNearUser) meetingPoint.lng + 0.00035 else meetingPoint.lng
            val confirmed = meetingPoint.status == MeetingPointStatus.CONFIRMED
            val sig = "mp_$confirmed"
            if (imageSignatureCache["wp_mp"] != sig) {
                style.addImage("wp_mp", MotorcycleMarkerHelper.getCompactMeetingPointBitmap(confirmed))
                imageSignatureCache["wp_mp"] = sig
            }
            waypointFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(mpLng, mpLat)).apply {
                    addStringProperty("icon_id", "wp_mp")
                    addStringProperty("title", "Meeting Point: ${meetingPoint.label}")
                    addStringProperty("snippet", "Status: ${meetingPoint.status.name}")
                }
            )
            pointsToFrame.add(LatLng(mpLat, mpLng))
        }

        effDest?.let {
            if (it.lat != 0.0 && it.lon != 0.0) {
                val sig = "dest_$destName"
                if (imageSignatureCache["wp_dest"] != sig) {
                    style.addImage("wp_dest", MotorcycleMarkerHelper.getDestinationMarkerBitmap(destName))
                    imageSignatureCache["wp_dest"] = sig
                }
                waypointFeatures.add(
                    Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)).apply {
                        addStringProperty("icon_id", "wp_dest")
                        addStringProperty("title", "Destination: $destName")
                        addStringProperty("snippet", "")
                    }
                )
                pointsToFrame.add(LatLng(it.lat, it.lon))
            }
        }

        style.getSourceAs<GeoJsonSource>(SRC_WAYPOINTS)?.setGeoJson(FeatureCollection.fromFeatures(waypointFeatures))

        riderProgressList.filter { it.lat != 0.0 && it.lng != 0.0 }.forEach {
            pointsToFrame.add(LatLng(it.lat, it.lng))
        }
        if (currentGps.latitude != 0.0 && currentGps.longitude != 0.0) {
            pointsToFrame.add(LatLng(currentGps.latitude, currentGps.longitude))
        }

        // 3. Camera updates — NEVER reset zoom level when user is exploring or zooming manually
        if (forceFit && pointsToFrame.isNotEmpty()) {
            fitCameraToBounds(mapboxMap, mapView, pointsToFrame)
        } else if (cameraMode == MapCameraMode.FOLLOW_RIDER && currentGps.latitude != 0.0) {
            val userPt = LatLng(currentGps.latitude, currentGps.longitude)
            val currentPos = mapboxMap.cameraPosition
            val preservedZoom = if (currentPos.zoom >= 11.5) currentPos.zoom else 15.5
            mapboxMap.animateCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder(currentPos)
                        .target(userPt)
                        .zoom(preservedZoom)
                        .bearing(currentGps.bearing.toDouble())
                        .build()
                ),
                450
            )
        }
    } catch (e: Throwable) {
        Log.e("MapLibreNavView", "Error in updateRouteAndWaypointLayers: ${e.message}", e)
    }
}

private fun updateRiderSymbolLayers(
    style: Style,
    riderProgressList: List<RiderProgress>,
    currentGps: RiderGpsData,
    displayedPositions: Map<String, LatLng>,
    loadedAvatars: Map<Int, android.graphics.Bitmap>,
    imageSignatureCache: MutableMap<String, String>
) {
    try {
        val partnerRingColors = listOf(
            "#EA580C", "#16A34A", "#9333EA", "#0891B2", "#DB2777", "#D97706"
        )

        val partnerFeatures = mutableListOf<Feature>()
        val remoteRiders = riderProgressList.filter { !it.isCurrentUser && it.lat != 0.0 && it.lng != 0.0 }
        val occupiedPoints = mutableListOf<Pair<Double, Double>>()
        if (currentGps.latitude != 0.0 && currentGps.longitude != 0.0) {
            occupiedPoints.add(currentGps.latitude to currentGps.longitude)
        }

        remoteRiders.forEachIndexed { idx, r ->
            val ringColor = partnerRingColors[abs(r.riderId) % partnerRingColors.size]
            val avatarBmp = loadedAvatars[r.riderId]
            val photoSig = avatarBmp?.let { System.identityHashCode(it) } ?: 0
            val iconId = "rider_icon_${r.riderId}"
            val sig = "${r.name}_${photoSig}_${r.isOnline}_$ringColor"
            if (style.getImage(iconId) == null || imageSignatureCache[iconId] != sig) {
                val bmp = MotorcycleMarkerHelper.getProfileAvatarMarkerBitmap(
                    name = r.name,
                    avatarBitmap = avatarBmp,
                    isOnline = r.isOnline,
                    ringColorHex = ringColor
                )
                style.addImage(iconId, bmp)
                imageSignatureCache[iconId] = sig
            }

            val basePt = displayedPositions["rider_${r.riderId}"] ?: LatLng(r.lat, r.lng)
            val isOverlapping = occupiedPoints.any { (olat, olon) ->
                abs(olat - basePt.latitude) < 0.00015 && abs(olon - basePt.longitude) < 0.00015
            }
            val displayLat = if (isOverlapping) basePt.latitude + 0.00012 * kotlin.math.cos(idx * 1.1) else basePt.latitude
            val displayLon = if (isOverlapping) basePt.longitude + 0.00012 * kotlin.math.sin(idx * 1.1) else basePt.longitude
            occupiedPoints.add(displayLat to displayLon)

            partnerFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(displayLon, displayLat)).apply {
                    addStringProperty("icon_id", iconId)
                    addNumberProperty("rider_id", r.riderId)
                    addStringProperty("title", "Rider: ${r.name}")
                    addStringProperty(
                        "snippet",
                        if (r.isOnline) "${r.speed.toInt()} km/h • ${r.lastUpdate}" else "Offline • ${r.lastUpdate}"
                    )
                }
            )
        }
        style.getSourceAs<GeoJsonSource>(SRC_PARTNER_RIDERS)?.setGeoJson(FeatureCollection.fromFeatures(partnerFeatures))

        val selfFeatures = mutableListOf<Feature>()
        if (currentGps.latitude != 0.0 && currentGps.longitude != 0.0) {
            val pt = displayedPositions["self"] ?: LatLng(currentGps.latitude, currentGps.longitude)
            val selfProgress = riderProgressList.firstOrNull { it.isCurrentUser }
            val selfId = selfProgress?.riderId ?: 0
            val selfAvatar = if (selfId > 0) loadedAvatars[selfId] else null
            val selfName = selfProgress?.name?.takeIf { it.isNotBlank() } ?: "You"
            val selfPhotoSig = selfAvatar?.let { System.identityHashCode(it) } ?: 0
            val selfIconId = "rider_icon_self"
            val sig = "${selfName}_${selfPhotoSig}_${currentGps.isGpsActive}"
            if (style.getImage(selfIconId) == null || imageSignatureCache[selfIconId] != sig) {
                val bmp = MotorcycleMarkerHelper.getProfileAvatarMarkerBitmap(
                    name = selfName,
                    avatarBitmap = selfAvatar,
                    isOnline = currentGps.isGpsActive,
                    ringColorHex = "#2563EB"
                )
                style.addImage(selfIconId, bmp)
                imageSignatureCache[selfIconId] = sig
            }
            selfFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(pt.longitude, pt.latitude)).apply {
                    addStringProperty("icon_id", selfIconId)
                    if (selfId > 0) addNumberProperty("rider_id", selfId)
                    addStringProperty("title", selfName)
                    addStringProperty("snippet", "${currentGps.speedKmh.toInt()} km/h")
                }
            )
        }
        style.getSourceAs<GeoJsonSource>(SRC_SELF_RIDER)?.setGeoJson(FeatureCollection.fromFeatures(selfFeatures))
    } catch (e: Throwable) {
        Log.e("MapLibreNavView", "Error updating rider SymbolLayers: ${e.message}", e)
    }
}

private fun fitCameraToBounds(mapboxMap: MapLibreMap, mapView: MapView, points: List<LatLng>) {
    val validPoints = points.filter {
        it.latitude in 6.0..38.0 && it.longitude in 65.0..100.0 && !it.latitude.isNaN() && !it.longitude.isNaN()
    }

    if (validPoints.isEmpty()) {
        mapboxMap.cameraPosition = CameraPosition.Builder().target(LatLng(20.5937, 78.9629)).zoom(5.0).build()
        return
    }

    val minLat = validPoints.minOf { it.latitude }
    val maxLat = validPoints.maxOf { it.latitude }
    val minLon = validPoints.minOf { it.longitude }
    val maxLon = validPoints.maxOf { it.longitude }

    val deltaLat = maxLat - minLat
    val deltaLon = maxLon - minLon
    val maxDelta = maxOf(deltaLat, deltaLon)

    val centerLat = ((minLat + maxLat) / 2.0) - (deltaLat * 0.05)
    val centerLon = (minLon + maxLon) / 2.0
    val center = LatLng(centerLat, centerLon)

    val targetZoom = when {
        maxDelta > 20.0 -> 4.8
        maxDelta > 12.0 -> 5.5
        maxDelta > 6.0 -> 6.4
        maxDelta > 3.0 -> 7.6
        maxDelta > 1.5 -> 8.8
        maxDelta > 0.8 -> 9.8
        maxDelta > 0.3 -> 11.0
        else -> 12.5
    }

    mapboxMap.cameraPosition = CameraPosition.Builder().target(center).zoom(targetZoom).build()

    if (validPoints.size >= 2) {
        val builder = LatLngBounds.Builder()
        for (p in validPoints) builder.include(p)
        val bounds = builder.build()

        val applyBounds = {
            try {
                val pad = (mapView.width * 0.12).toInt().coerceIn(50, 110)
                if (mapView.width > pad * 2 && mapView.height > pad * 2) {
                    mapboxMap.easeCamera(CameraUpdateFactory.newLatLngBounds(bounds, pad), 500)
                }
            } catch (_: Throwable) {
                mapboxMap.cameraPosition = CameraPosition.Builder().target(center).zoom(targetZoom).build()
            }
        }
        mapView.post(applyBounds)
        mapView.postDelayed(applyBounds, 250)
    }
}

private fun safeStartLocationService(context: Context, tripId: Int) {
    try {
        val serviceIntent = Intent(context, RiderLocationService::class.java).apply {
            action = RiderLocationService.ACTION_START_SERVICE
            putExtra(RiderLocationService.EXTRA_TRIP_ID, tripId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    } catch (e: Throwable) {
        Log.e("FullNavigationScreen", "Service start error: ${e.message}")
    }
}

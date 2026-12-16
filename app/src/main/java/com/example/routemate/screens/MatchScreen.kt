package com.example.routemate.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.components.RiderCard
import com.example.routemate.components.ServerConfigDialog
import com.example.routemate.data.remote.ApiConstants
import com.example.routemate.data.remote.DynamicRoutingEngine
import com.example.routemate.data.remote.NetworkStateHolder
import com.example.routemate.models.AppSettingsState
import com.example.routemate.models.Rider
import com.example.routemate.ui.theme.*
import com.example.routemate.utils.LocationDisplayFormatter
import com.example.routemate.viewmodel.MatchViewModel
import com.example.routemate.viewmodel.RideRequestViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchScreen(
    onSelectRider: (Rider) -> Unit,
    onOpenIncomingRequests: () -> Unit = {},
    onOpenSentRequests: () -> Unit = {},
    onOpenConnections: () -> Unit = {},
    isProfileCompleted: Boolean = true,
    onCompleteProfileClick: () -> Unit = {},
    viewModel: MatchViewModel = viewModel(),
    rideRequestViewModel: RideRequestViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val requestUiState by rideRequestViewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode

    var riderToConnect by remember { mutableStateOf<Rider?>(null) }
    var showProfileRequiredDialog by remember { mutableStateOf(false) }
    var startLocation by remember { mutableStateOf("") }
    var startLat by remember { mutableStateOf<Double?>(null) }
    var startLng by remember { mutableStateOf<Double?>(null) }
    var startLocationSource by remember { mutableStateOf("none") } // "gps", "manual", "none"
    var isDetectingStartLocation by remember { mutableStateOf(false) }
    var startLocationError by remember { mutableStateOf<String?>(null) }
    var travelDate by remember { mutableStateOf("") }
    var proposedBudget by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.loadRiders()
        rideRequestViewModel.loadPendingCount()
        while (true) {
            kotlinx.coroutines.delay(10000)
            rideRequestViewModel.loadPendingCount()
            viewModel.loadRiders()
        }
    }

    LaunchedEffect(requestUiState.successMessage) {
        requestUiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            rideRequestViewModel.clearMessages()
        }
    }

    LaunchedEffect(requestUiState.errorMessage) {
        requestUiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            rideRequestViewModel.clearMessages()
        }
    }

    val destinations = listOf("All", "Ooty", "Coorg", "Kodaikanal", "Munnar", "Chikmagalur", "Goa", "Ladakh", "Manali", "Spiti Valley", "Wayanad", "Pondicherry", "Yelagiri")
    val experienceLevels = listOf("Any", "Beginner", "Intermediate", "Experienced")

    @Suppress("OPT_IN_USAGE")
    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = {
            viewModel.loadRiders()
            rideRequestViewModel.loadPendingCount()
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isDark) DarkBackground else IceBlue)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF071A3C), Color(0xFF124D91), Color(0xFF20A6C9))
                        )
                    )
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "FIND YOUR RIDING PARTNER",
                            color = Color(0xFF42D9F5),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Match with riders\nheading your way",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 26.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFF42D9F5).copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    "${uiState.riders.size} riders available",
                                    color = Color(0xFF42D9F5),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF42D9F5).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.TwoWheeler,
                            contentDescription = null,
                            tint = Color(0xFF42D9F5),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // Profile Completion Guard Banner
            if (!isProfileCompleted) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Complete your rider profile to access this feature.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "You must complete personal, motorcycle, and experience details before sending ride requests or matching.",
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                        Button(
                            onClick = onCompleteProfileClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Complete", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Quick Access Tab Cards: Incoming Requests, Sent Requests, Partners (equally sized)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val tealGradient = Brush.horizontalGradient(
                    colors = listOf(Color(0xFF087BCE), Color(0xFF079BB5))
                )

                // Incoming Requests Tab Card
                Card(
                    onClick = onOpenIncomingRequests,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, Color(0xFF16D9E8).copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tealGradient)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Inbox,
                                    contentDescription = "Incoming Requests",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (requestUiState.pendingCount > 0) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFFEF4444)
                                ) {
                                    Text(
                                        text = "${requestUiState.pendingCount}",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Incoming Requests",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Sent Requests Tab Card
                Card(
                    onClick = onOpenSentRequests,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DarkSurface else Color.White
                    ),
                    border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFDCE6F5))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF087BCE).copy(alpha = 0.14f),
                                            Color(0xFF16D9E8).copy(alpha = 0.22f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Outbox,
                                contentDescription = "Sent Requests",
                                tint = if (isDark) Cyan else OceanBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Sent Requests",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Partners Tab Card
                Card(
                    onClick = onOpenConnections,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) DarkSurface else Color.White
                    ),
                    border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFDCE6F5))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF15803D).copy(alpha = 0.14f),
                                            Color(0xFF10B981).copy(alpha = 0.22f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Handshake,
                                contentDescription = "Partners",
                                tint = AccentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Partners",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

        // Search & Filter Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isDark) DarkSurface else Color.White
            ),
            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(3.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Search Destination",
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DarkTextPrimary else DeepNavy,
                    fontSize = 14.sp
                )

                OutlinedTextField(
                    value = uiState.destination,
                    onValueChange = { viewModel.setDestination(it) },
                    placeholder = { Text("Search Ooty, Coorg, Ladakh, Goa...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, tint = if (isDark) Cyan else OceanBlue, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.destination.isNotBlank()) {
                            IconButton(onClick = { viewModel.clearDestination() }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF6FAFF),
                        unfocusedContainerColor = if (isDark) DarkSurfaceVariant else Color(0xFFF6FAFF),
                        focusedBorderColor = if (isDark) Cyan else OceanBlue,
                        unfocusedBorderColor = if (isDark) DarkBorder else Color(0xFFDCE6F5),
                        focusedTextColor = if (isDark) DarkTextPrimary else DeepNavy,
                        unfocusedTextColor = if (isDark) DarkTextPrimary else DeepNavy
                    )
                )

                // Dynamic Nominatim Geocoding Autocomplete Overlay
                if (uiState.isSearchingSuggestions) {
                    Surface(
                        color = if (isDark) DarkSurfaceVariant else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Cyan, strokeWidth = 2.dp)
                            Text("Searching Indian destinations...", fontSize = 12.sp, color = if (isDark) DarkTextSecondary else Color.Gray)
                        }
                    }
                } else if (uiState.suggestions.isNotEmpty()) {
                    Surface(
                        color = if (isDark) DarkSurfaceVariant else Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, (if (isDark) Cyan else OceanBlue).copy(alpha = 0.4f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            uiState.suggestions.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectSuggestion(item) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        tint = if (isDark) Cyan else OceanBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayName.split(",").firstOrNull()?.trim() ?: item.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isDark) DarkTextPrimary else DeepNavy
                                        )
                                        Text(
                                            text = item.displayName,
                                            fontSize = 11.sp,
                                            color = if (isDark) DarkTextSecondary else Color.Gray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = (if (isDark) DarkBorder else IceBlue).copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                // Destination Quick Suggestion Cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    destinations.forEach { place ->
                        val isSelected = if (place == "All") uiState.destination.isBlank() else uiState.destination.equals(place, ignoreCase = true)
                        Surface(
                            onClick = { viewModel.setDestination(if (place == "All") "" else place) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) Color(0xFF079BB5) else (if (isDark) DarkBorder else Color(0xFFDCE6F5))
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (isSelected) {
                                            Brush.horizontalGradient(listOf(Color(0xFF087BCE), Color(0xFF079BB5)))
                                        } else {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    if (isDark) DarkSurfaceVariant else Color(0xFFF3F8FF),
                                                    if (isDark) DarkSurfaceVariant else Color(0xFFF3F8FF)
                                                )
                                            )
                                        }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = place,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else (if (isDark) DarkTextSecondary else DeepNavy)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = if (isDark) DarkBorder else IceBlue)

                // Budget Slider Filter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Max Budget",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DarkTextPrimary else DeepNavy,
                        fontSize = 14.sp
                    )
                    Surface(
                        color = Color(0xFF079BB5).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF079BB5).copy(alpha = 0.3f))
                    ) {
                        Text(
                            "₹${uiState.maxBudget.roundToInt()}",
                            color = Color(0xFF079BB5),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Slider(
                    value = uiState.maxBudget,
                    onValueChange = { viewModel.setMaxBudget(it) },
                    valueRange = 500f..40000f,
                    steps = 39,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF087BCE),
                        activeTrackColor = Color(0xFF079BB5),
                        inactiveTrackColor = if (isDark) DarkBorder else Color(0xFFDCE6F5)
                    )
                )

                HorizontalDivider(color = if (isDark) DarkBorder else IceBlue)

                // Experience Level Filter
                Text(
                    "Rider Experience Level",
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DarkTextPrimary else DeepNavy,
                    fontSize = 14.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    experienceLevels.forEach { exp ->
                        val isSelected = uiState.experience == exp
                        Surface(
                            onClick = { viewModel.setExperience(exp) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkSurfaceVariant else Color(0xFFF1F6FD)),
                            border = BorderStroke(1.dp, if (isSelected) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkBorder else Color(0xFFDCE6F5))),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = exp,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) (if (isDark) DeepNavy else Color.White) else (if (isDark) DarkTextSecondary else DeepNavy),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Available Riders (${uiState.riders.size})",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) DarkTextPrimary else DeepNavy
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Cyan
                    )
                }
                IconButton(
                    onClick = { viewModel.loadRiders() },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = if (isDark) Cyan else OceanBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Server Error Banner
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
                        onClick = { viewModel.loadRiders() },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Riders List / Empty State
        if (uiState.isLoading && uiState.riders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Cyan)
            }
        } else if (uiState.errorMessage != null && uiState.riders.isEmpty()) {
            // Error banner with Retry button is already displayed above; do not show misleading "No riders match your filters"
            Spacer(Modifier.height(8.dp))
        } else if (uiState.riders.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                ),
                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        "No riders match your filters",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                    Text(
                        "Try widening your budget or selecting 'All' destinations",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
            }
        } else {
            uiState.riders.forEach { rider ->
                RiderCard(
                    rider = rider,
                    onViewDetails = onSelectRider,
                    onConnectClick = { selected ->
                        if (!isProfileCompleted) {
                            showProfileRequiredDialog = true
                        } else {
                            riderToConnect = selected
                            startLocation = if (selected.startingPoint.isNotBlank()) selected.startingPoint else ""
                            travelDate = selected.dates
                            proposedBudget = if (selected.budget > 0) selected.budget.toString() else ""
                            message = "Hey ${selected.name}! Saw your ride to ${selected.destination}. Would love to ride together!"
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
    }

    // Snackbar Host
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(16.dp)
    )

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

    // SEND RIDE REQUEST DIALOG
    if (riderToConnect != null) {
        val targetRider = riderToConnect!!
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }
        var requestDestination by remember(targetRider) { mutableStateOf(targetRider.destination) }
        var dialogValidationError by remember(targetRider) { mutableStateOf<String?>(null) }
        var isSubmittingRequest by remember(targetRider) { mutableStateOf(false) }

        val fetchLiveGpsStart: () -> Unit = {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val gpsEnabled = lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
            if (!gpsEnabled) {
                isDetectingStartLocation = false
                startLocationError = "GPS is disabled. Enable location services or enter your starting city manually."
            } else {
                isDetectingStartLocation = true
                startLocationError = null
                try {
                    fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { loc ->
                            val handleLoc: (android.location.Location?) -> Unit = { actualLoc ->
                                if (actualLoc != null) {
                                    coroutineScope.launch(Dispatchers.IO) {
                                        var cityName: String? = null
                                        try {
                                            val geocoder = Geocoder(context, Locale.getDefault())
                                            @Suppress("DEPRECATION")
                                            val addresses = geocoder.getFromLocation(actualLoc.latitude, actualLoc.longitude, 1)
                                            val addr = addresses?.firstOrNull()
                                            val cand = addr?.locality ?: addr?.subLocality ?: addr?.subAdminArea ?: addr?.adminArea
                                            if (!cand.isNullOrBlank() && !LocationDisplayFormatter.isCoordinateOrIdString(cand)) {
                                                cityName = cand
                                            }
                                        } catch (_: Exception) {}

                                        if (cityName == null) {
                                            val rev = DynamicRoutingEngine.reverseGeocode(actualLoc.latitude, actualLoc.longitude, "")
                                            if (rev.isNotBlank() && !LocationDisplayFormatter.isCoordinateOrIdString(rev)) {
                                                cityName = rev
                                            }
                                        }

                                        withContext(Dispatchers.Main) {
                                            startLat = actualLoc.latitude
                                            startLng = actualLoc.longitude
                                            if (!cityName.isNullOrBlank()) {
                                                startLocation = cityName!!
                                                startLocationSource = "gps"
                                                startLocationError = null
                                            } else {
                                                startLocationSource = "gps"
                                                startLocationError = "GPS coordinates captured, but city name lookup failed. Please enter your city name."
                                            }
                                            isDetectingStartLocation = false
                                        }
                                    }
                                } else {
                                    isDetectingStartLocation = false
                                    startLocationError = "Unable to retrieve current GPS location. Please enter your starting city manually."
                                }
                            }

                            if (loc != null) {
                                handleLoc(loc)
                            } else {
                                fusedClient.lastLocation
                                    .addOnSuccessListener { lastLoc -> handleLoc(lastLoc) }
                                    .addOnFailureListener {
                                        isDetectingStartLocation = false
                                        startLocationError = "Current GPS location unavailable. Enter starting city manually."
                                    }
                            }
                        }
                        .addOnFailureListener {
                            isDetectingStartLocation = false
                            startLocationError = "Could not fetch GPS location. Enter starting city manually."
                        }
                } catch (_: SecurityException) {
                    isDetectingStartLocation = false
                    startLocationError = "Location permission denied. Enter starting city manually."
                }
            }
        }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { perms ->
            val granted = (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
                (perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
            if (granted) {
                fetchLiveGpsStart()
            } else {
                isDetectingStartLocation = false
                startLocationError = "Location permission denied. You can enter your starting location manually."
            }
        }

        LaunchedEffect(targetRider.id) {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                fetchLiveGpsStart()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        }

        AlertDialog(
            onDismissRequest = { riderToConnect = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Cyan.copy(alpha = 0.2f) else OceanBlue.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        "Send Ride Request",
                        fontWeight = FontWeight.Bold,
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
                        "Invite ${targetRider.name} to ride together. When accepted, you will become connected riding partners.",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.DarkGray
                    )

                    if (dialogValidationError != null) {
                        Text(
                            text = dialogValidationError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = startLocation,
                        onValueChange = {
                            startLocation = it
                            startLocationSource = "manual"
                            startLat = null
                            startLng = null
                            dialogValidationError = null
                        },
                        label = { Text("Starting City / Location *") },
                        placeholder = {
                            Text(if (isDetectingStartLocation) "Detecting current GPS location..." else "e.g. Chennai, Bengaluru")
                        },
                        trailingIcon = {
                            if (isDetectingStartLocation) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = if (isDark) Cyan else OceanBlue
                                )
                            } else {
                                IconButton(onClick = {
                                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (hasFine || hasCoarse) {
                                        fetchLiveGpsStart()
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                        )
                                    }
                                }) {
                                    Icon(
                                        Icons.Default.MyLocation,
                                        contentDescription = "Detect GPS Location",
                                        tint = if (isDark) Cyan else OceanBlue
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    if (startLocationSource == "gps" && startLat != null && startLng != null) {
                        Text(
                            text = "Using Current GPS Location (${String.format(Locale.US, "%.4f, %.4f", startLat, startLng)})",
                            fontSize = 11.sp,
                            color = if (isDark) Cyan else OceanBlue,
                            fontWeight = FontWeight.Medium
                        )
                    } else if (startLocationSource == "manual" && startLocation.isNotBlank()) {
                        Text(
                            text = "Manual Starting Location",
                            fontSize = 11.sp,
                            color = if (isDark) DarkTextSecondary else Color.Gray,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (startLocationError != null) {
                        Text(
                            text = startLocationError!!,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = requestDestination,
                        onValueChange = { requestDestination = it; dialogValidationError = null },
                        label = { Text("Trip Destination *") },
                        placeholder = { Text("e.g. Pondicherry") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = travelDate,
                        onValueChange = { travelDate = it; dialogValidationError = null },
                        label = { Text("Travel Date *") },
                        placeholder = { Text("e.g. Nov 15-17, 2026") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = proposedBudget,
                        onValueChange = { proposedBudget = it.filter { c -> c.isDigit() } },
                        label = { Text("Proposed Budget (₹)") },
                        placeholder = { Text("e.g. 2500") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Invitation Note / Message") },
                        placeholder = { Text("Introduce yourself and share ride details...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 4,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmittingRequest && !isDetectingStartLocation,
                    onClick = {
                        val receiverId = targetRider.id.toIntOrNull() ?: return@Button
                        val cleanStart = startLocation.trim()
                        val finalDestination = requestDestination.trim()
                        val cleanDate = travelDate.trim()
                        if (cleanStart.isBlank()) {
                            dialogValidationError = "Please enter or detect your starting location"
                            return@Button
                        }
                        if (finalDestination.isBlank()) {
                            dialogValidationError = "Please enter a trip destination"
                            return@Button
                        }
                        if (cleanDate.isBlank()) {
                            dialogValidationError = "Please enter a travel date"
                            return@Button
                        }

                        val budgetInt = proposedBudget.toIntOrNull() ?: targetRider.budget
                        isSubmittingRequest = true
                        coroutineScope.launch(Dispatchers.IO) {
                            val resolvedStart = if (startLat != null && startLng != null) {
                                Pair(startLat!!, startLng!!)
                            } else {
                                DynamicRoutingEngine.geocodeLocation(cleanStart)?.let { Pair(it.lat, it.lon) }
                            }
                            val resolvedDest = DynamicRoutingEngine.geocodeLocation(finalDestination)?.let { Pair(it.lat, it.lon) }

                            withContext(Dispatchers.Main) {
                                isSubmittingRequest = false
                                rideRequestViewModel.sendRideRequest(
                                    receiverId = receiverId,
                                    startLocation = cleanStart,
                                    startLat = resolvedStart?.first,
                                    startLng = resolvedStart?.second,
                                    destination = finalDestination,
                                    destLat = resolvedDest?.first,
                                    destLng = resolvedDest?.second,
                                    travelDate = cleanDate,
                                    proposedBudget = budgetInt,
                                    message = message,
                                    teamId = targetRider.teamId,
                                    onSuccess = {
                                        riderToConnect = null
                                    }
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Cyan else OceanBlue,
                        contentColor = if (isDark) DeepNavy else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSubmittingRequest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = if (isDark) DeepNavy else Color.White
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSubmittingRequest) "Sending..." else "Send Request", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { riderToConnect = null }) {
                    Text("Cancel", color = if (isDark) DarkTextSecondary else Color.Gray)
                }
            }
        )
    }
}
}

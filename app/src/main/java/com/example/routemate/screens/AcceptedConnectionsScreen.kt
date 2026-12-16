package com.example.routemate.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.data.remote.RideConnectionDto
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.example.routemate.viewmodel.RideRequestViewModel
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcceptedConnectionsScreen(
    onBack: () -> Unit,
    onViewIncomingRequests: () -> Unit = {},
    onViewSentRequests: () -> Unit = {},
    onOpenEmergencySos: () -> Unit = {},
    onOpenRiderFeedback: () -> Unit = {},
    onOpenGroupChat: (teamId: Int, teamName: String) -> Unit = { _, _ -> },
    onStartFullNavigation: (tripId: Int, startCity: String, destCity: String, meetingCity: String, entryMode: com.example.routemate.models.NavigationEntryMode) -> Unit = { _, _, _, _, _ -> },
    viewModel: RideRequestViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode
    val context = LocalContext.current

    var connectionToDisconnect by remember { mutableStateOf<RideConnectionDto?>(null) }
    var selectedSharedTripConnection by remember { mutableStateOf<RideConnectionDto?>(null) }
    var selectedMeetingPointConnection by remember { mutableStateOf<RideConnectionDto?>(null) }
    var selectedChatConnection by remember { mutableStateOf<RideConnectionDto?>(null) }
    var selectedBudgetConnection by remember { mutableStateOf<RideConnectionDto?>(null) }
    var selectedProfileConnection by remember { mutableStateOf<RideConnectionDto?>(null) }
    var isEditingMeetingPoint by remember { mutableStateOf(false) }
    var editedMeetingPointText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadConnections()
        while (true) {
            kotlinx.coroutines.delay(8000)
            viewModel.loadConnections()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Accepted Connections",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )
                        if (uiState.connections.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF2E7D32)
                            ) {
                                Text(
                                    "${uiState.connections.size}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (isDark) Cyan else DeepNavy
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onOpenRiderFeedback) {
                        Icon(
                            Icons.Default.RateReview,
                            contentDescription = "Rider Feedback",
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Rider Feedback",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Cyan else OceanBlue
                        )
                    }
                    IconButton(onClick = { viewModel.loadConnections() }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh Partners",
                            tint = if (isDark) Cyan else OceanBlue
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                )
            )
        },
        containerColor = if (isDark) DarkBackground else IceBlue
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quick Navigation Shortcuts
            OutlinedButton(
                onClick = onOpenRiderFeedback,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (isDark) Cyan else OceanBlue),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isDark) Cyan else OceanBlue
                )
            ) {
                Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Rider Feedback", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewIncomingRequests,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFD0E1F9)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isDark) Cyan else OceanBlue
                    )
                ) {
                    Icon(Icons.Default.Inbox, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Incoming", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onViewSentRequests,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFD0E1F9)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isDark) Cyan else OceanBlue
                    )
                ) {
                    Icon(Icons.Default.Outbox, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sent", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (uiState.isLoadingConnections && uiState.connections.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Cyan)
                }
            } else if (uiState.errorMessage != null && uiState.connections.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DarkSurface else Color.White
                        ),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                "Unable to Load Partners",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = if (isDark) DarkTextPrimary else DeepNavy
                            )
                            Text(
                                uiState.errorMessage ?: "Please check your connection or log in again.",
                                fontSize = 13.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray
                            )
                            Button(
                                onClick = { viewModel.loadConnections() },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isDark) Cyan else OceanBlue),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (uiState.connections.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDark) DarkSurface else Color.White
                        ),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Cyan.copy(alpha = 0.15f) else OceanBlue.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Handshake,
                                    contentDescription = null,
                                    tint = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                "No Connected Riders Yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = if (isDark) DarkTextPrimary else DeepNavy
                            )
                            Text(
                                "Connect with riders to plan trips and share live locations.",
                                fontSize = 13.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onBack,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDark) Cyan else OceanBlue,
                                        contentColor = if (isDark) DeepNavy else Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Find Riders", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onBack,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isDark) Cyan else OceanBlue),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = if (isDark) Cyan else OceanBlue
                                    )
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Explore Teams", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.connections, key = { it.connection_id }) { conn ->
                        AcceptedConnectionCard(
                            connection = conn,
                            isDark = isDark,
                            onViewProfile = { selectedProfileConnection = conn },
                            onViewSharedTrip = {
                                onStartFullNavigation(
                                    conn.team_id ?: conn.trip_id ?: 1,
                                    (conn.start_location ?: "Chennai").ifBlank { "Chennai" },
                                    (conn.destination ?: "Pondicherry").ifBlank { "Pondicherry" },
                                    "",
                                    com.example.routemate.models.NavigationEntryMode.DIRECT_TRIP
                                )
                            },
                            onOpenChat = {
                                onOpenGroupChat(conn.team_id ?: conn.connection_id, (conn.team_name ?: "Ride Group Chat").ifBlank { "Ride Group Chat" })
                            },
                            onViewMeetingPoint = {
                                onStartFullNavigation(
                                    conn.team_id ?: conn.trip_id ?: 1,
                                    (conn.start_location ?: "Chennai").ifBlank { "Chennai" },
                                    (conn.destination ?: "Pondicherry").ifBlank { "Pondicherry" },
                                    (conn.meeting_point ?: "").ifBlank { "" },
                                    com.example.routemate.models.NavigationEntryMode.MEETING_POINT
                                )
                            },
                            onAccessBudget = { selectedBudgetConnection = conn },
                            onAccessSos = onOpenEmergencySos,
                            onDisconnect = { connectionToDisconnect = conn }
                        )
                    }
                }
            }
        }
    }

    // VIEW PROFILE DIALOG
    if (selectedProfileConnection != null) {
        val conn = selectedProfileConnection!!
        AlertDialog(
            onDismissRequest = { selectedProfileConnection = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                    Text("${conn.partner_name}'s Profile", fontWeight = FontWeight.Bold, color = if (isDark) DarkTextPrimary else DeepNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Motorcycle: ${conn.motorcycle_brand_model} (${conn.motorcycle_cc} CC)", fontSize = 13.sp)
                    Text("Experience: ${conn.riding_experience}", fontSize = 13.sp)
                    if (conn.partner_email.isNotBlank()) Text("Email: ${conn.partner_email}", fontSize = 13.sp)
                    if (conn.partner_phone.isNotBlank()) Text("Phone: ${conn.partner_phone}", fontSize = 13.sp)
                    if (conn.riding_styles.isNotBlank()) Text("Riding Style: ${conn.riding_styles}", fontSize = 13.sp)
                    Text("Rating: ⭐ ${conn.rating} (${conn.review_count} verified reviews)", fontSize = 13.sp)
                    if (conn.partner_city.isNotBlank()) {
                        Text(
                            "City: ${com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(conn.partner_city, "Location unavailable")}",
                            fontSize = 13.sp
                        )
                    }
                    if (conn.partner_bio.isNotBlank()) Text("Bio: \"${conn.partner_bio}\"", fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                    Text("Riding Status: ${conn.riding_status}", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(onClick = { selectedProfileConnection = null }) { Text("Close") }
            }
        )
    }

    // VIEW SHARED TRIP DIALOG
    if (selectedSharedTripConnection != null) {
        val conn = selectedSharedTripConnection!!
        AlertDialog(
            onDismissRequest = { selectedSharedTripConnection = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AltRoute, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                    Text("Shared Team Trip", fontWeight = FontWeight.Bold, color = if (isDark) DarkTextPrimary else DeepNavy)
                }
            },
            text = {
                val cleanRoute = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(conn.start_location, conn.destination, conn.route)
                val cleanMp = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(conn.meeting_point, "Meeting point pending")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Team: ${conn.team_name ?: "RouteMate Riding Group"}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (isDark) DarkTextPrimary else DeepNavy)
                    Text("Route: $cleanRoute", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = if (isDark) Cyan else OceanBlue)
                    Text("Travel Date: ${conn.travel_date}", fontSize = 13.sp)
                    Text("Total Trip Budget: ₹${conn.budget}", fontSize = 13.sp)
                    Text("Distance: ${conn.distance ?: "150 km"} • Duration: ${conn.duration ?: "Weekend Tour"}", fontSize = 13.sp)
                    Text("Active Members: ${conn.members_count ?: 2} riders", fontSize = 13.sp)
                    Text("Meeting Point: $cleanMp", fontSize = 13.sp)
                    Text("Status: Confirmed Active Partners", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val gmmIntentUri = Uri.parse("geo:0,0?q=${Uri.encode("${conn.start_location} to ${conn.destination}")}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                        mapIntent.setPackage("com.google.android.apps.maps")
                        try { context.startActivity(mapIntent) } catch (_: Exception) {}
                        selectedSharedTripConnection = null
                    }
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View Route Map")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedSharedTripConnection = null }) { Text("Close") }
            }
        )
    }

    // MEETING POINT DIALOG
    if (selectedMeetingPointConnection != null) {
        val conn = selectedMeetingPointConnection!!
        val cleanStart = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(conn.start_location, "Starting location unavailable")
        val cleanDest = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(conn.destination, "Destination unavailable")
        val initialPoint = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(
            conn.meeting_point,
            "Meeting point near $cleanStart"
        )
        val mpLat = conn.meeting_point_lat
        val mpLng = conn.meeting_point_lng
        val resolvedPoint by produceState(initialValue = initialPoint, key1 = conn.meeting_point, key2 = mpLat, key3 = mpLng) {
            if ((conn.meeting_point.isNullOrBlank() || com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(conn.meeting_point))
                && mpLat != null && mpLng != null
            ) {
                value = com.example.routemate.data.remote.DynamicRoutingEngine.reverseGeocode(
                    mpLat,
                    mpLng,
                    initialPoint
                )
            }
        }
        AlertDialog(
            onDismissRequest = { 
                selectedMeetingPointConnection = null 
                isEditingMeetingPoint = false
            },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFE53935))
                    Text("Ride Meeting Point", fontWeight = FontWeight.Bold, color = if (isDark) DarkTextPrimary else DeepNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Route: $cleanStart → $cleanDest", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    
                    if (isEditingMeetingPoint) {
                        OutlinedTextField(
                            value = editedMeetingPointText,
                            onValueChange = { editedMeetingPointText = it },
                            label = { Text("Set New Meeting Location") },
                            placeholder = { Text("e.g. Chengalpattu Toll Plaza, NH 45") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { isEditingMeetingPoint = false }) {
                                Text("Cancel")
                            }
                            Spacer(Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    val newPt = editedMeetingPointText.trim()
                                    if (newPt.isNotBlank()) {
                                        viewModel.updateMeetingPoint(
                                            connectionId = conn.connection_id,
                                            teamId = conn.team_id,
                                            meetingPoint = newPt
                                        ) {
                                            isEditingMeetingPoint = false
                                            selectedMeetingPointConnection = null
                                        }
                                    }
                                }
                            ) {
                                Text("Save & Share")
                            }
                        }
                    } else {
                        Surface(
                            color = if (isDark) DarkSurfaceVariant else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Meeting Location:", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
                                Text(resolvedPoint, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isDark) Cyan else OceanBlue)
                                if (conn.meeting_point_lat != null && conn.meeting_point_lng != null) {
                                    Text("Map pin confirmed for live navigation", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Destination: $cleanDest", fontSize = 12.sp, color = if (isDark) DarkTextSecondary else Color.DarkGray)
                            TextButton(onClick = {
                                editedMeetingPointText = conn.meeting_point ?: ""
                                isEditingMeetingPoint = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Change Point", fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (!isEditingMeetingPoint) {
                    Button(
                        onClick = {
                            val targetLocation = conn.meeting_point ?: "${conn.start_location} highway toll"
                            val gmmIntentUri = if (conn.meeting_point_lat != null && conn.meeting_point_lng != null) {
                                Uri.parse("geo:${conn.meeting_point_lat},${conn.meeting_point_lng}?q=${conn.meeting_point_lat},${conn.meeting_point_lng}(${Uri.encode(targetLocation)})")
                            } else {
                                Uri.parse("geo:0,0?q=${Uri.encode(targetLocation)}")
                            }
                            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                            mapIntent.setPackage("com.google.android.apps.maps")
                            try { context.startActivity(mapIntent) } catch (_: Exception) {}
                            selectedMeetingPointConnection = null
                        }
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open in Maps")
                    }
                }
            },
            dismissButton = {
                if (!isEditingMeetingPoint) {
                    TextButton(onClick = { selectedMeetingPointConnection = null }) { Text("Close") }
                }
            }
        )
    }

    // DIRECT CHAT MODAL
    if (selectedChatConnection != null) {
        val conn = selectedChatConnection!!
        AlertDialog(
            onDismissRequest = { selectedChatConnection = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Chat, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                    Text("Chat with ${conn.partner_name}", fontWeight = FontWeight.Bold, color = if (isDark) DarkTextPrimary else DeepNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Direct rider-to-rider communication for your ${conn.destination} trip.", fontSize = 13.sp)
                    if (conn.partner_phone.isNotBlank()) {
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${conn.partner_phone}"))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isDark) Cyan else OceanBlue)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call Rider (${conn.partner_phone})")
                        }
                    }
                    Text("Authorized communication channel active.", fontSize = 11.sp, color = Color(0xFF2E7D32))
                }
            },
            confirmButton = {
                Button(onClick = { selectedChatConnection = null }) { Text("Close Chat") }
            }
        )
    }

    // BUDGET SPLITTER MODAL
    if (selectedBudgetConnection != null) {
        val conn = selectedBudgetConnection!!
        AlertDialog(
            onDismissRequest = { selectedBudgetConnection = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Calculate, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                    Text("Trip Budget Splitter", fontWeight = FontWeight.Bold, color = if (isDark) DarkTextPrimary else DeepNavy)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Estimated Trip Budget: ₹${conn.budget}", fontWeight = FontWeight.Bold)
                    Text("Per Rider Share: ₹${conn.budget / 2} (50/50 Equal Split)", fontSize = 13.sp)
                    Text("Categories: Fuel, Tolls, Food & Accommodation.", fontSize = 12.sp, color = Color.Gray)
                }
            },
            confirmButton = {
                Button(onClick = { selectedBudgetConnection = null }) { Text("Got It") }
            }
        )
    }

    // DISCONNECT CONFIRMATION DIALOG
    if (connectionToDisconnect != null) {
        val conn = connectionToDisconnect!!
        AlertDialog(
            onDismissRequest = { connectionToDisconnect = null },
            containerColor = if (isDark) DarkSurface else Color.White,
            icon = {
                Icon(
                    Icons.Default.LinkOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    "Disconnect Riding Partner?",
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )
            },
            text = {
                Text(
                    "Are you sure you want to disconnect from ${conn.partner_name}? You will no longer be connected for the ${conn.destination} ride.",
                    fontSize = 13.sp,
                    color = if (isDark) DarkTextSecondary else Color.DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = conn.connection_id
                        connectionToDisconnect = null
                        viewModel.disconnectConnection(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Disconnect", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { connectionToDisconnect = null }) {
                    Text("Cancel", color = if (isDark) DarkTextSecondary else Color.Gray)
                }
            }
        )
    }
}

/**
 * Card fulfilling all 6 items of Requirement 6:
 * - View Rider Profile.
 * - View Shared Trip.
 * - Open Chat.
 * - View Meeting Point.
 * - Access Budget Splitter.
 * - Access Emergency SOS.
 */
@Composable
private fun AcceptedConnectionCard(
    connection: RideConnectionDto,
    isDark: Boolean,
    onViewProfile: () -> Unit,
    onViewSharedTrip: () -> Unit,
    onOpenChat: () -> Unit,
    onViewMeetingPoint: () -> Unit,
    onAccessBudget: () -> Unit,
    onAccessSos: () -> Unit,
    onDisconnect: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DarkSurface else Color.White
        ),
        border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Avatar, Name, Verified Badge, Rating
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.routemate.components.RiderAvatar(
                        name = connection.partner_name,
                        avatarUrl = connection.partnerAvatar,
                        size = 50.dp
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = connection.partner_name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = if (isDark) DarkTextPrimary else DeepNavy
                            )
                            if (connection.partner_is_verified) {
                                Icon(
                                    Icons.Default.Verified,
                                    contentDescription = "Verified Rider",
                                    tint = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = "Rider #${connection.partner_id} • ${if (!connection.team_name.isNullOrBlank()) connection.team_name else "Connected Partner"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDark) DarkTextSecondary else Color.Gray
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${connection.rating} (${connection.review_count} reviews)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) DarkTextSecondary else Color.DarkGray
                            )
                        }
                    }
                }

                Surface(
                    color = Color(0xFF2E7D32).copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            "Connected",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32)
                        )
                    }
                }
            }

            // Motorcycle Specs
            Surface(
                color = if (isDark) DarkSurfaceVariant else Color(0xFFF4F7FC),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${connection.motorcycle_brand_model} (${connection.motorcycle_cc} CC)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                    Text(
                        text = "Exp: ${connection.riding_experience}",
                        fontSize = 11.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
            }

            // Route Details Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                if (isDark) Color(0xFF0C2740) else Color(0xFFE3F2FD),
                                if (isDark) Color(0xFF13385C) else Color(0xFFBBDEFB)
                            )
                        )
                    )
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cleanRouteText = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(
                            connection.start_location,
                            connection.destination,
                            connection.route
                        )
                        Text(
                            text = cleanRouteText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (connection.budget > 0) {
                            Text(
                                text = "₹${connection.budget}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isDark) Cyan else OceanBlue
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = connection.travel_date,
                                fontSize = 11.sp,
                                color = if (isDark) DarkTextSecondary else Color.DarkGray
                            )
                        }

                        if (!connection.meeting_point.isNullOrBlank()) {
                            val cleanMeeting = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(
                                connection.meeting_point,
                                "Meeting point"
                            )
                            Text(
                                text = "🚩 $cleanMeeting",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Cyan else OceanBlue,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Action Buttons Grid with Consistent RouteMate Blue Styling
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val buttonColor = if (isDark) Cyan else OceanBlue
                val buttonTextColor = if (isDark) DeepNavy else Color.White

                // Row 1: View Profile & Start Trip
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onViewProfile,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = buttonTextColor),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = buttonTextColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View Profile", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = buttonTextColor)
                    }

                    Button(
                        onClick = onViewSharedTrip,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = buttonTextColor),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, tint = buttonTextColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Start Trip", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = buttonTextColor)
                    }
                }

                // Row 2: Open Chat & Meeting Point
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = buttonTextColor),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, tint = buttonTextColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Chat", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = buttonTextColor)
                    }

                    Button(
                        onClick = onViewMeetingPoint,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = buttonTextColor),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = buttonTextColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Meeting Point", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = buttonTextColor)
                    }
                }

                // Row 3: Budget Splitter & Emergency SOS
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAccessBudget,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = buttonTextColor),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.CurrencyRupee, contentDescription = null, tint = buttonTextColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Budget Splitter", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = buttonTextColor)
                    }

                    Button(
                        onClick = onAccessSos,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Emergency SOS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                // Disconnect Button
                TextButton(
                    onClick = onDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Disconnect Partner", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

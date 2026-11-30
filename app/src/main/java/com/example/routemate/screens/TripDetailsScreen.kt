package com.example.routemate.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.R
import com.example.routemate.components.PrimaryButton
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.example.routemate.viewmodel.TripDetailsViewModel

@Composable
fun TripDetailsScreen(
    tripId: String = "1",
    title: String,
    startingPoint: String,
    destination: String,
    date: String,
    distance: String,
    duration: String,
    budget: Int,
    meetingPoint: String,
    riderCount: String,
    onBack: () -> Unit,
    onOpenEmergencySos: () -> Unit = {},
    onStartLiveNavigation: () -> Unit = {},
    isTeam: Boolean = false,
    initialIsMember: Boolean = false,
    initialIsRequested: Boolean = false,
    initialIsOwnTeam: Boolean = false,
    isProfileCompleted: Boolean = true,
    onCompleteProfileClick: () -> Unit = {},
    viewModel: TripDetailsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode
    var showProfileRequiredDialog by remember { mutableStateOf(false) }

    LaunchedEffect(tripId, isTeam, initialIsMember, initialIsRequested, initialIsOwnTeam) {
        viewModel.initialize(
            tripId = tripId,
            isTeam = isTeam,
            initialIsMember = initialIsMember,
            initialIsRequested = initialIsRequested,
            initialIsOwnTeam = initialIsOwnTeam
        )
    }

    val imageRes = when (destination.lowercase()) {
        "pondicherry" -> R.drawable.img_pondicherry
        "yelagiri" -> R.drawable.img_yelagiri
        "ooty" -> R.drawable.img_ooty
        "goa" -> R.drawable.img_goa
        else -> R.drawable.img_hero_banner
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDark) DarkBackground else IceBlue)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = destination,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF101D40).copy(alpha = 0.6f), Color(0xFF101D40).copy(alpha = 0.9f))
                                )
                            )
                    )

                    // Top Action Bar overlay: Back button and Emergency SOS button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(38.dp)
                                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Red SOS Quick Action Button
                        Button(
                            onClick = onOpenEmergencySos,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                Icons.Default.Sos,
                                contentDescription = "Emergency SOS",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "SOS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        val cleanStart = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(startingPoint, "Starting location unavailable")
                        val cleanDest = com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(destination, "Destination unavailable")
                        Text(
                            cleanDest,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            "$cleanStart → $cleanDest",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified Rider / Host",
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    HorizontalDivider(color = if (isDark) DarkBorder else IceBlue)

                    DetailRow("Dates", date, isDark)
                    DetailRow("Total Distance", distance, isDark)
                    DetailRow("Estimated Duration", duration, isDark)
                    DetailRow("Estimated Budget", "₹$budget", isDark, isHighlight = true)
                    DetailRow("Meeting Point", com.example.routemate.utils.LocationDisplayFormatter.sanitizePlace(meetingPoint, "Meeting point pending"), isDark)
                    DetailRow("Riders", riderCount, isDark)
                    DetailRow("Rider Verification", "Verified ✓", isDark, isHighlight = true)

                    if (isTeam) {
                        HorizontalDivider(color = if (isDark) DarkBorder else IceBlue)
                        Text(
                            text = "Team Members (${uiState.teamMembers.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )
                        if (uiState.isLoadingMembers) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (uiState.teamMembers.isEmpty()) {
                            Text(
                                text = "Leader confirmed • Open for riders",
                                fontSize = 12.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                uiState.teamMembers.forEach { member ->
                                    Surface(
                                        color = if (isDark) DarkBackground else IceBlue,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = member.name ?: "Rider",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) DarkTextPrimary else DeepNavy
                                                )
                                                val meta = listOfNotNull(
                                                    member.motorcycleBrandModel?.takeIf { it.isNotBlank() },
                                                    member.cityState?.takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        fontSize = 11.sp,
                                                        color = if (isDark) DarkTextSecondary else Color.Gray
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = if (member.role == "leader") {
                                                    (if (isDark) Cyan else OceanBlue).copy(alpha = 0.18f)
                                                } else {
                                                    AccentGreen.copy(alpha = 0.16f)
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = if (member.role == "leader") "Leader" else "Joined",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (member.role == "leader") (if (isDark) Cyan else OceanBlue) else AccentGreen,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.message != null) {
                        Surface(
                            color = AccentGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentGreen)
                                Text(
                                    uiState.message ?: "",
                                    color = AccentGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (uiState.errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                uiState.errorMessage ?: "",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = onStartLiveNavigation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Cyan,
                            contentColor = DeepNavy
                        )
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Live GPS Navigation", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }

                    Spacer(Modifier.height(4.dp))

                    PrimaryButton(
                        text = when {
                            uiState.isLoading -> "Submitting Request..."
                            uiState.isOwnTeam -> "Your Team ✓"
                            uiState.isMember -> "Joined ✓"
                            uiState.isRequested -> "Requested to Join ✓"
                            isTeam -> "Request to Join Team"
                            else -> "Request to Join Ride"
                        },
                        onClick = {
                            if (!isProfileCompleted) {
                                showProfileRequiredDialog = true
                            } else {
                                viewModel.requestJoin(tripId, isTeam = isTeam)
                            }
                        },
                        enabled = !uiState.isOwnTeam && !uiState.isMember && !uiState.isRequested && !uiState.isLoading
                    )

                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, if (isDark) Cyan else DeepNavy)
                    ) {
                        Text("← Back to Browse", color = if (isDark) Cyan else DeepNavy, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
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
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    isDark: Boolean,
    isHighlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color = if (isDark) DarkTextSecondary else Color.Gray,
            fontSize = 13.sp
        )
        Text(
            value,
            color = if (isHighlight) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkTextPrimary else DeepNavy),
            fontWeight = if (isHighlight) FontWeight.ExtraBold else FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

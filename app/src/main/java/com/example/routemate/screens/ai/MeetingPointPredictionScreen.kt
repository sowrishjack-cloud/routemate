package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun MeetingPointPredictionScreen(
    onBack: () -> Unit,
    initialTripId: Int? = null,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var tripIdStr by remember { mutableStateOf(initialTripId?.toString() ?: "1") }

    LaunchedEffect(initialTripId) {
        val tid = initialTripId ?: 1
        viewModel.loadMeetingPointPrediction(tid)
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Meeting-Point Lateness ETA",
                subtitle = "Live Member Arrival, Delay & Split Warnings",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { AiFeedbackBanner(state.errorMessage, state.actionSuccess) { viewModel.clearFeedback() } }

            item {
                AiSectionCard {
                    Text("Trip / Team Access Check", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                    Text(
                        "Only accepted riders of the trip can access live GPS ETA predictions.",
                        fontSize = 12.sp,
                        color = AiPalette.MutedText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = tripIdStr,
                            onValueChange = { tripIdStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Trip / Team ID") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { tripIdStr.toIntOrNull()?.let { viewModel.loadMeetingPointPrediction(it) } },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Predict ETA", color = Color.White)
                        }
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.meetingPointPrediction?.let { mp ->
                if (!mp.hasMeetingPoint) {
                    item {
                        AiSectionCard {
                            Text(mp.message ?: "No meeting point configured for this trip yet.", color = AiPalette.MutedText)
                        }
                    }
                } else {
                    item {
                        AiSectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF0D9488))
                                Column {
                                    Text(mp.teamName.ifBlank { "Active Group Ride" }, fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                                    Text("Meeting Point: ${mp.meetingPoint?.label ?: "Waypoint"} (${mp.meetingPoint?.status ?: "pending"})", fontSize = 12.sp, color = AiPalette.MutedText)
                                }
                            }
                            if (mp.groupSplitWarning) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AiPalette.Amber.copy(alpha = 0.14f)
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AiPalette.Amber)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Group Split Warning: Rider arrival gap >= 15 mins.",
                                            color = AiPalette.Amber,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(mp.predictions) { pred ->
                        AiSectionCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    pred.riderName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = AiPalette.DeepNavy,
                                    modifier = Modifier.weight(1f)
                                )
                                val pillBg = when {
                                    pred.offRouteWarning -> AiPalette.Danger.copy(alpha = 0.14f)
                                    pred.isLikelyLate -> AiPalette.Amber.copy(alpha = 0.14f)
                                    else -> AiPalette.Emerald.copy(alpha = 0.14f)
                                }
                                val pillFg = when {
                                    pred.offRouteWarning -> AiPalette.Danger
                                    pred.isLikelyLate -> AiPalette.Amber
                                    else -> AiPalette.Emerald
                                }
                                AiPillBadge(pred.status, pillBg, pillFg)
                            }
                            if (pred.hasGps) {
                                Text(
                                    "ETA: ${pred.expectedArrivalTime} (${pred.etaMinutes ?: "--"} min) • ${pred.distanceRemainingKm ?: "--"} km away • ~${pred.predictedSpeedKmh ?: "--"} km/h",
                                    fontSize = 12.sp,
                                    color = AiPalette.MutedText
                                )
                                if (pred.delayMinutes > 0) {
                                    Text("Predicted delay behind group: +${pred.delayMinutes} mins", fontSize = 12.sp, color = AiPalette.Amber, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                Text("Waiting for live GPS telemetry from this rider.", fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.routemate.screens.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.data.remote.RidingBehaviourHistoryItemDto
import com.example.routemate.viewmodel.AiIntelligenceViewModel
import java.util.Locale

@Composable
fun RidingBehaviourScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var selectedRideForDetails by remember { mutableStateOf<RidingBehaviourHistoryItemDto?>(null) }

    LaunchedEffect(Unit) {
        viewModel.analyzeBehaviourScore()
    }

    val activeDetail = selectedRideForDetails
    if (activeDetail != null) {
        BackHandler {
            selectedRideForDetails = null
        }
        RideBehaviourDetailsScreen(
            ride = activeDetail,
            onBack = { selectedRideForDetails = null }
        )
        return
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Riding Behaviour Score",
                subtitle = "GPS Smoothness & Speed Discipline Analytics",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.analyzeBehaviourScore() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Score", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { AiFeedbackBanner(state.errorMessage, state.actionSuccess) { viewModel.clearFeedback() } }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AiPalette.OceanBlue) }
            }

            state.behaviourData?.let { b ->
                // 1. Overall Riding Score Summary Card
                item {
                    AiSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Speed, contentDescription = null, tint = AiPalette.OceanBlue)
                                Text(
                                    "Overall Riding Score",
                                    fontWeight = FontWeight.Bold,
                                    color = AiPalette.DeepNavy,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AiPillBadge(
                                text = if (b.reliableData) "GPS (${b.gpsSamplesUsed} pts)" else "Needs Telemetry",
                                bgColor = if (b.reliableData) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                textColor = if (b.reliableData) AiPalette.Emerald else AiPalette.Amber
                            )
                        }

                        if (b.reliableData && b.overallScore != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(96.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { (b.overallScore / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxSize(),
                                        strokeWidth = 9.dp,
                                        color = scoreTint(b.overallScore),
                                        trackColor = AiPalette.IceBg
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${b.overallScore}",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = AiPalette.DeepNavy
                                        )
                                        Text("/ 100", fontSize = 11.sp, color = AiPalette.MutedText)
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        b.rideTitle ?: "Latest Tracked Ride",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AiPalette.DeepNavy,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${String.format(Locale.US, "%.1f", b.distanceKm)} km • ${formatRideDuration(b.durationMinutes)} • Avg ${b.avgSpeedKmh.toInt()} km/h",
                                        fontSize = 12.sp,
                                        color = AiPalette.MutedText
                                    )
                                    if (b.trendDelta != 0) {
                                        val prefix = if (b.trendDelta > 0) "+" else ""
                                        val isPositive = b.trendDelta > 0
                                        AiPillBadge(
                                            text = "Trend ${prefix}${b.trendDelta} pts",
                                            bgColor = if (isPositive) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                            textColor = if (isPositive) AiPalette.Emerald else AiPalette.Amber
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            BehaviourMetricRow("Smoothness", b.smoothnessScore ?: 0, b.smoothnessLabel)
                            BehaviourMetricRow("Speed Discipline", b.speedDisciplineScore ?: 0, b.speedDisciplineLabel)
                            BehaviourMetricRow("Acceleration Control", b.accelerationScore ?: 0, b.accelerationControlLabel)
                            BehaviourMetricRow("Braking Behaviour", b.brakingScore ?: 0, b.brakingBehaviourLabel)
                        } else {
                            // Honest empty / insufficient telemetry state — never displays 100/100 defaults
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AiPalette.IceBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.GpsNotFixed, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(32.dp))
                                    Text(
                                        "Not enough riding data to calculate your score.",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = AiPalette.DeepNavy,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Record at least 5 consecutive GPS samples during an active moving ride to evaluate smoothness, speed discipline, acceleration, and braking.",
                                        fontSize = 12.sp,
                                        color = AiPalette.MutedText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Text(
                            "Performance analytics only — does not trigger crash detection or emergency alerts.",
                            fontSize = 11.sp,
                            color = AiPalette.MutedText
                        )
                    }
                }

                // 2. Riding Performance Insights Section (data-driven only)
                if (b.insights.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Insights, contentDescription = null, tint = AiPalette.Emerald)
                                Text(
                                    "Riding Performance Insights",
                                    fontWeight = FontWeight.Bold,
                                    color = AiPalette.DeepNavy,
                                    fontSize = 15.sp
                                )
                            }
                            b.insights.forEach { insight ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Default.AutoGraph, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                    Text(insight, fontSize = 12.sp, color = AiPalette.DeepNavy, lineHeight = 17.sp)
                                }
                            }
                        }
                    }
                }

                // 3. Recent Score History Header
                item {
                    Text(
                        "Recent Score History (${b.history.size})",
                        fontWeight = FontWeight.Bold,
                        color = AiPalette.DeepNavy,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (b.history.isEmpty()) {
                    item {
                        AiSectionCard {
                            Text(
                                "No completed GPS ride scores recorded yet. Complete a ride with live tracking enabled to view per-ride analytics.",
                                fontSize = 13.sp,
                                color = AiPalette.MutedText
                            )
                        }
                    }
                } else {
                    items(b.history, key = { "${it.tripId}_${it.id}" }) { h ->
                        RideHistoryCard(
                            ride = h,
                            onClick = { selectedRideForDetails = h }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BehaviourMetricRow(title: String, score: Int, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "$title ($label)",
                fontSize = 12.sp,
                color = AiPalette.DeepNavy,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "$score/100",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = scoreTint(score)
            )
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp),
            color = scoreTint(score),
            trackColor = AiPalette.IceBg
        )
    }
}

@Composable
private fun RideHistoryCard(
    ride: RidingBehaviourHistoryItemDto,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = AiPalette.CardBg,
        border = BorderStroke(1.dp, AiPalette.CardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Ride Score pill on left + Date/Time right-aligned without overlap
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AiPillBadge(
                    text = "Ride Score: ${ride.overallScore}/100",
                    bgColor = scoreTint(ride.overallScore).copy(alpha = 0.14f),
                    textColor = scoreTint(ride.overallScore)
                )
                Text(
                    text = ride.computedAt,
                    fontSize = 11.sp,
                    color = AiPalette.MutedText,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = ride.rideTitle.ifBlank { "Ride #${ride.tripId ?: ride.id}" },
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = AiPalette.DeepNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Middle Section: Clean 2-column metrics layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MetricPairRow("Smoothness", "${ride.smoothnessScore}/100")
                    MetricPairRow("Acceleration", "${ride.accelerationScore}/100")
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MetricPairRow("Speed Discipline", "${ride.speedDisciplineScore}/100")
                    MetricPairRow("Braking", "${ride.brakingScore}/100")
                }
            }

            HorizontalDivider()

            // Bottom Section: Distance, Duration, View Details link
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${String.format(Locale.US, "%.1f", ride.distanceKm)} km • ${formatRideDuration(ride.durationMinutes)}",
                    fontSize = 12.sp,
                    color = AiPalette.MutedText,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "View Details",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AiPalette.OceanBlue,
                        softWrap = false,
                        maxLines = 1
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "View Details",
                        tint = AiPalette.OceanBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricPairRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = AiPalette.MutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, softWrap = false)
    }
}

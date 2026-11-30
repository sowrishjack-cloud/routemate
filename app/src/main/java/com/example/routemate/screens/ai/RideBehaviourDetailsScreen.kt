package com.example.routemate.screens.ai

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.data.remote.RidingBehaviourHistoryItemDto
import com.example.routemate.data.remote.SpeedSampleDto
import java.util.Locale

@Composable
fun RideBehaviourDetailsScreen(
    ride: RidingBehaviourHistoryItemDto,
    onBack: () -> Unit
) {
    val positives = buildList {
        if (ride.smoothnessScore >= 80) add("Consistent throttle transitions across recorded GPS segments (Smoothness ${ride.smoothnessScore}/100).")
        if (ride.harshBrakeEvents == 0) add("Zero hard-braking events recorded across ${ride.gpsSamplesUsed} GPS samples.")
        if (ride.harshAccelEvents == 0) add("Zero aggressive acceleration bursts detected during this ride.")
        if (ride.overspeedEvents == 0 && ride.maxSpeedKmh > 0) add("Maintained controlled touring speed under 95 km/h throughout the ride (Max ${String.format(Locale.US, "%.1f", ride.maxSpeedKmh)} km/h).")
        if (isEmpty() && ride.overallScore >= 70) add("Balanced overall riding telemetry (${ride.overallScore}/100) with stable pace.")
    }

    val suggestions = buildList {
        if (ride.harshBrakeEvents > 0) add("${ride.harshBrakeEvents} hard braking interval(s) recorded — anticipate corners and intersections earlier to smooth deceleration.")
        if (ride.harshAccelEvents > 0) add("${ride.harshAccelEvents} sudden acceleration spike(s) detected — rolling on throttle smoothly improves fuel efficiency and tire grip.")
        if (ride.overspeedEvents > 0) add("Speed exceeded 95 km/h on ${ride.overspeedEvents} GPS point(s); easing high-speed stretches boosts Speed Discipline.")
        if (ride.smoothnessScore < 75) add("Moderate speed fluctuations detected; holding steady cruising gears between checkpoints raises smoothness.")
        if (isEmpty()) add("Continue logging live GPS trips to track long-term consistency and pacing trends.")
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Ride Behaviour Details",
                subtitle = ride.rideTitle.ifBlank { "Trip #${ride.tripId ?: ride.id}" },
                onBack = onBack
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
            // 1. Score Summary Card with Circular Indicator
            item {
                AiSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(86.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { (ride.overallScore / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxSize(),
                                strokeWidth = 8.dp,
                                color = scoreTint(ride.overallScore),
                                trackColor = AiPalette.IceBg
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${ride.overallScore}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AiPalette.DeepNavy
                                )
                                Text("/ 100", fontSize = 10.sp, color = AiPalette.MutedText)
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                ride.rideTitle.ifBlank { "Recorded Ride" },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AiPalette.DeepNavy,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                ride.computedAt,
                                fontSize = 12.sp,
                                color = AiPalette.MutedText
                            )
                            AiPillBadge(
                                "${ride.gpsSamplesUsed} GPS Points",
                                AiPalette.IceBg,
                                AiPalette.OceanBlue
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    // Distance, Duration, Avg Speed, Max Speed
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricTile(
                            label = "Distance",
                            value = String.format(Locale.US, "%.1f km", ride.distanceKm),
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = "Duration",
                            value = formatRideDuration(ride.durationMinutes),
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            label = "Avg / Max",
                            value = "${ride.avgSpeedKmh.toInt()}/${ride.maxSpeedKmh.toInt()} km/h",
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }

            // 2. Speed History Graph Card
            item {
                AiSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Timeline, contentDescription = null, tint = AiPalette.OceanBlue)
                        Text(
                            "Speed History Graph",
                            fontWeight = FontWeight.Bold,
                            color = AiPalette.DeepNavy,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        if (ride.maxSpeedKmh > 0) {
                            AiPillBadge("Peak ${ride.maxSpeedKmh.toInt()} km/h", AiPalette.IceBg, AiPalette.OceanBlue)
                        }
                    }

                    if (ride.speedSeries.size >= 2) {
                        SpeedHistoryCanvas(
                            samples = ride.speedSeries,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .padding(top = 8.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(ride.speedSeries.first().timeLabel, fontSize = 11.sp, color = AiPalette.MutedText)
                            Text("${ride.speedSeries.size} plotted telemetry intervals", fontSize = 11.sp, color = AiPalette.MutedText)
                            Text(ride.speedSeries.last().timeLabel, fontSize = 11.sp, color = AiPalette.MutedText)
                        }
                    } else {
                        Text(
                            "Insufficient consecutive speed timestamps stored for charting this ride.",
                            fontSize = 12.sp,
                            color = AiPalette.MutedText
                        )
                    }
                }
            }

            // 3. Smoothness & Telemetry Breakdown Card
            item {
                AiSectionCard {
                    Text("Telemetry & Smoothness Analysis", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 15.sp)
                    DetailScoreBar("Smoothness", ride.smoothnessScore)
                    DetailScoreBar("Speed Discipline", ride.speedDisciplineScore)
                    DetailScoreBar("Acceleration Control", ride.accelerationScore)
                    DetailScoreBar("Braking Behaviour", ride.brakingScore)

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EventCounterTile(
                            label = "Harsh Accel",
                            count = ride.harshAccelEvents,
                            accent = if (ride.harshAccelEvents > 0) AiPalette.Amber else AiPalette.Emerald,
                            modifier = Modifier.weight(1f)
                        )
                        EventCounterTile(
                            label = "Hard Braking",
                            count = ride.harshBrakeEvents,
                            accent = if (ride.harshBrakeEvents > 0) AiPalette.Danger else AiPalette.Emerald,
                            modifier = Modifier.weight(1f)
                        )
                        EventCounterTile(
                            label = "> 95 km/h",
                            count = ride.overspeedEvents,
                            accent = if (ride.overspeedEvents > 0) AiPalette.Amber else AiPalette.Emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Positive Observations Card
            if (positives.isNotEmpty()) {
                item {
                    AiSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiPalette.Emerald)
                            Text("Positive Riding Observations", fontWeight = FontWeight.Bold, color = AiPalette.Emerald, fontSize = 15.sp)
                        }
                        positives.forEach { obs ->
                            Text("• $obs", fontSize = 12.sp, color = AiPalette.DeepNavy, lineHeight = 17.sp)
                        }
                    }
                }
            }

            // 5. Suggestions for Improvement Card
            item {
                AiSectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.TipsAndUpdates, contentDescription = null, tint = AiPalette.OceanBlue)
                        Text("Suggestions for Improvement", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 15.sp)
                    }
                    suggestions.forEach { sug ->
                        Text("• $sug", fontSize = 12.sp, color = AiPalette.MutedText, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedHistoryCanvas(
    samples: List<SpeedSampleDto>,
    modifier: Modifier = Modifier
) {
    val maxSpeed = (samples.maxOfOrNull { it.speedKmh } ?: 60.0).coerceAtLeast(40.0) * 1.15
    val lineColor = AiPalette.OceanBlue
    val cyan = AiPalette.CyanAccent

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padBottom = 10f
        val padTop = 10f
        val usableH = (h - padTop - padBottom).coerceAtLeast(20f)

        // Horizontal reference grid lines
        for (i in 0..3) {
            val y = padTop + (usableH * i / 3f)
            drawLine(
                color = Color(0xFFD6E4F5),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.2f
            )
        }

        val pts = samples.mapIndexed { idx, s ->
            val x = if (samples.size == 1) w / 2f else (idx.toFloat() / (samples.size - 1)) * w
            val ratio = (s.speedKmh / maxSpeed).toFloat().coerceIn(0f, 1f)
            val y = padTop + usableH * (1f - ratio)
            Offset(x, y)
        }

        if (pts.size >= 2) {
            val fillPath = Path().apply {
                moveTo(pts.first().x, h - padBottom)
                pts.forEach { lineTo(it.x, it.y) }
                lineTo(pts.last().x, h - padBottom)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(cyan.copy(alpha = 0.30f), Color.Transparent)
                )
            )

            val strokePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }

        pts.forEach { pt ->
            drawCircle(color = cyan, radius = 6f, center = pt)
            drawCircle(color = lineColor, radius = 3.5f, center = pt)
        }
    }
}

@Composable
private fun DetailMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = AiPalette.IceBg
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AiPalette.DeepNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, fontSize = 11.sp, color = AiPalette.MutedText, maxLines = 1)
        }
    }
}

@Composable
private fun EventCounterTile(label: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("$count", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = accent)
            Text(label, fontSize = 11.sp, color = AiPalette.DeepNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DetailScoreBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = AiPalette.DeepNavy, fontWeight = FontWeight.Medium)
            Text("$score / 100", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = scoreTint(score))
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

internal fun scoreTint(score: Int): Color = when {
    score >= 82 -> Color(0xFF168568)
    score >= 68 -> Color(0xFF1764C0)
    else -> Color(0xFFD97706)
}

internal fun formatRideDuration(minutes: Int): String {
    if (minutes <= 0) return "--"
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m} min"
}

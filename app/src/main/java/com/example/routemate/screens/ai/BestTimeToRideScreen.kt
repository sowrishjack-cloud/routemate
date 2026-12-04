package com.example.routemate.screens.ai

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun BestTimeToRideScreen(
    initialDestination: String = "",
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var startingLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf(initialDestination) }
    var travelDate by remember { mutableStateOf("") }
    var departureTime by remember { mutableStateOf("") }
    val presets = listOf("Ooty", "Coorg", "Leh Ladakh", "Goa", "Munnar", "Spiti Valley")

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Best Time to Ride",
                subtitle = "Open-Meteo Weather Intelligence & Departure Window",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AiFeedbackBanner(state.errorMessage, state.actionSuccess) { viewModel.clearFeedback() }
            }

            item {
                AiSectionCard {
                    Text("Starting Location", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = startingLocation,
                        onValueChange = { startingLocation = it },
                        placeholder = { Text("Enter starting city (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Destination *", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        placeholder = { Text("Enter destination (e.g. Ooty, Leh)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Travel Date", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = travelDate,
                                onValueChange = { travelDate = it },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Preferred Departure", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = departureTime,
                                onValueChange = { departureTime = it },
                                placeholder = { Text("e.g. 05:30 AM") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { dest ->
                            FilterChip(
                                selected = destination.equals(dest, ignoreCase = true),
                                onClick = {
                                    destination = dest
                                    viewModel.loadBestTime(dest, startingLocation, travelDate, departureTime)
                                },
                                label = { Text(dest, fontSize = 12.sp) }
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.loadBestTime(destination, startingLocation, travelDate, departureTime) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Analyze Weather & Best Riding Window", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.bestTimeData?.let { forecast ->
                item {
                    AiSectionCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(forecast.destination, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AiPalette.DeepNavy)
                                val routeLine = buildString {
                                    append("${forecast.difficulty} • Altitude ${forecast.altitudeMeters}m")
                                    if (!forecast.estimatedRidingDuration.isNullOrBlank()) {
                                        append(" • Est. Ride ${forecast.estimatedRidingDuration}")
                                    }
                                }
                                Text(routeLine, color = AiPalette.MutedText, fontSize = 12.sp)
                            }
                            AiPillBadge(
                                if (forecast.liveForecastAvailable) "Live Open-Meteo" else "Forecast Unavailable",
                                if (forecast.liveForecastAvailable) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                if (forecast.liveForecastAvailable) AiPalette.Emerald else AiPalette.Amber
                            )
                        }

                        HorizontalDivider()

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = AiPalette.OceanBlue)
                            Column {
                                Text("Recommended Departure & Riding Window", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.recommendedDepartureTime ?: "05:30 AM – 06:30 AM", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.DeepNavy)
                                if (!forecast.bestRidingWindow.isNullOrBlank()) {
                                    Text(forecast.bestRidingWindow, fontSize = 12.sp, color = AiPalette.MutedText)
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WbSunny, contentDescription = null, tint = AiPalette.Amber)
                            Column {
                                Text("Best Seasonal Period", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.recommendedTravelPeriod, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AiPalette.DeepNavy)
                                Text(forecast.seasonalPattern, fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CloudQueue, contentDescription = null, tint = Color(0xFF0284C7))
                            Column {
                                Text("Weather Summary", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.liveWeatherSummary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = AiPalette.DeepNavy)
                            }
                        }
                    }
                }

                if (forecast.rainAndWindWarnings.isNotEmpty() || forecast.safetyRecommendations.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Text("Warnings & Safety Recommendations", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                            forecast.rainAndWindWarnings.forEach { w ->
                                Text("⚠ $w", fontSize = 12.sp, color = AiPalette.Danger, fontWeight = FontWeight.Medium)
                            }
                            forecast.safetyRecommendations.forEach { rec ->
                                Text("• $rec", fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                        }
                    }
                }

                if (forecast.forecast7Days.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Text("7-Day Open-Meteo Forecast", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                forecast.forecast7Days.forEach { day ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = AiPalette.IceBg,
                                        modifier = Modifier.width(126.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(day.date, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = AiPalette.DeepNavy)
                                            Text("${day.tempMinC.toInt()}°–${day.tempMaxC.toInt()}°C", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.OceanBlue)
                                            Text("Rain: ${day.rainProbabilityPct}%", fontSize = 11.sp, color = if (day.rainProbabilityPct >= 50) AiPalette.Danger else AiPalette.MutedText)
                                            Text("Wind: ${day.windMaxKmh.toInt()} km/h", fontSize = 11.sp, color = AiPalette.MutedText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (forecast.explanation.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Text("Forecast Basis & Reasoning", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                            forecast.explanation.forEach { line ->
                                Text("• $line", fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

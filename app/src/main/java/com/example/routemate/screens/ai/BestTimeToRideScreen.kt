package com.example.routemate.screens.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.WbSunny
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
    initialDestination: String = "Ooty",
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var query by remember { mutableStateOf(initialDestination) }
    val presets = listOf("Ooty", "Coorg", "Leh Ladakh", "Goa", "Munnar", "Spiti Valley")

    LaunchedEffect(initialDestination) {
        viewModel.loadBestTime(initialDestination)
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Best Time to Ride",
                subtitle = "Historical Crowd Patterns + Open-Meteo 7-Day Forecast",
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
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Destination") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { dest ->
                            FilterChip(
                                selected = query.equals(dest, ignoreCase = true),
                                onClick = {
                                    query = dest
                                    viewModel.loadBestTime(dest)
                                },
                                label = { Text(dest, fontSize = 12.sp) }
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.loadBestTime(query) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Predict Best Riding Window", color = Color.White, fontWeight = FontWeight.SemiBold)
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
                                Text("${forecast.difficulty} • Altitude ${forecast.altitudeMeters}m", color = AiPalette.MutedText, fontSize = 12.sp)
                            }
                            AiPillBadge(
                                if (forecast.liveForecastAvailable) "Live Weather" else "Historical",
                                if (forecast.liveForecastAvailable) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                if (forecast.liveForecastAvailable) AiPalette.Emerald else AiPalette.Amber
                            )
                        }

                        HorizontalDivider()

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WbSunny, contentDescription = null, tint = AiPalette.Amber)
                            Column {
                                Text("Recommended Travel Window", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.recommendedTravelPeriod, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AiPalette.DeepNavy)
                                Text(forecast.seasonalPattern, fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = AiPalette.OceanBlue)
                            Column {
                                Text("Crowd Forecast (${forecast.historicalTripsAnalyzed} DB trips)", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.crowdPrediction, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = AiPalette.DeepNavy)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CloudQueue, contentDescription = null, tint = Color(0xFF0284C7))
                            Column {
                                Text("Live 7-Day Weather Summary", fontSize = 11.sp, color = AiPalette.MutedText)
                                Text(forecast.liveWeatherSummary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = AiPalette.DeepNavy)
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
                                            Text(day.condition, fontSize = 11.sp, color = AiPalette.Emerald)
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

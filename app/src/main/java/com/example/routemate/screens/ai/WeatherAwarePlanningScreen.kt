package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun WeatherAwarePlanningScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var startingLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var travelDate by remember { mutableStateOf("") }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Weather-Aware Planning",
                subtitle = "Route-Section Weather & Rider Reliability",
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
                    Text("Starting Location", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = startingLocation,
                        onValueChange = { startingLocation = it },
                        placeholder = { Text("Enter starting city") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Destination", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        placeholder = { Text("Enter destination") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Travel Date (Optional)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = travelDate,
                        onValueChange = { travelDate = it },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { viewModel.loadWeatherAwarePlanning(startingLocation, destination, travelDate) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Analyze Route Weather", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.weatherPlanningData?.let { plan ->
                item {
                    AiSectionCard {
                        val riskColor = if (plan.postponeRecommended) AiPalette.Danger else if (plan.weatherRisk.contains("Moderate")) AiPalette.Amber else AiPalette.Emerald
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${plan.startingLocation} → ${plan.destination}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AiPalette.DeepNavy, modifier = Modifier.weight(1f))
                            AiPillBadge(plan.weatherRisk, riskColor.copy(alpha = 0.14f), riskColor)
                        }
                        Text("${plan.distanceKm} km • ${plan.durationFormatted}", fontSize = 12.sp, color = AiPalette.OceanBlue)
                        HorizontalDivider()
                        Text(plan.departureAdvice, fontSize = 13.sp, color = if (plan.postponeRecommended) AiPalette.Danger else AiPalette.DeepNavy)
                        Text("Your Reliability: ${plan.riderReliability}", fontSize = 12.sp, color = AiPalette.MutedText)
                    }
                }

                items(plan.routeWeatherSections) { sec ->
                    AiSectionCard {
                        Text(sec.section, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.DeepNavy)
                        Text(
                            "${sec.condition} • Temp: ${sec.temperatureC?.toString() ?: "--"}°C • Rain: ${sec.rainProbabilityPct?.toString() ?: "--"}% • Wind: ${sec.windSpeedKmh?.toString() ?: "--"} km/h",
                            fontSize = 12.sp,
                            color = AiPalette.MutedText
                        )
                    }
                }
            }
        }
    }
}

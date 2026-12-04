package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
fun MountainSafetyScreen(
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
                title = "Rider Safety Advisor",
                subtitle = "Weather, Terrain, Gear & Concern Assessment",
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
                        placeholder = { Text("Enter starting city (optional)") },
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
                        onClick = { viewModel.loadSafetyAdvisor(startingLocation, destination, travelDate) },
                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.OceanBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Run Safety Assessment", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.safetyAdvisorData?.let { safety ->
                item {
                    AiSectionCard {
                        val badgeColor = when {
                            safety.concernLevel.contains("High", ignoreCase = true) -> AiPalette.Danger
                            safety.concernLevel.contains("Moderate", ignoreCase = true) -> AiPalette.Amber
                            else -> AiPalette.Emerald
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(safety.destination, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AiPalette.DeepNavy, modifier = Modifier.weight(1f))
                            AiPillBadge(safety.concernLevel, badgeColor.copy(alpha = 0.14f), badgeColor)
                        }
                        Text("Reason: ${safety.concernReason}", fontSize = 12.sp, color = AiPalette.MutedText)
                        HorizontalDivider()
                        Text(safety.routeSafetySummary, fontSize = 13.sp, color = AiPalette.DeepNavy)
                        Text("Weather: ${safety.weatherSummary}", fontSize = 12.sp, color = AiPalette.OceanBlue)
                        Text("Break Intervals: ${safety.breakIntervals}", fontSize = 12.sp, color = AiPalette.MutedText)
                    }
                }

                if (safety.weatherWarnings.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Text("Weather Warnings", fontWeight = FontWeight.Bold, color = AiPalette.Danger)
                            safety.weatherWarnings.forEach { w -> Text("⚠ $w", fontSize = 12.sp, color = AiPalette.Danger) }
                        }
                    }
                }

                item {
                    AiSectionCard {
                        Text("Mountain & Highway Precautions", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                        safety.mountainPrecautions.forEach { p -> Text("• $p", fontSize = 12.sp, color = AiPalette.MutedText) }
                        safety.highwayRecommendations.forEach { h -> Text("• $h", fontSize = 12.sp, color = AiPalette.MutedText) }
                        Spacer(Modifier.height(6.dp))
                        Text("Protective Gear & Emergency Prep", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                        safety.protectiveEquipment.forEach { g -> Text("• $g", fontSize = 12.sp, color = AiPalette.MutedText) }
                        safety.emergencyPreparation.forEach { e -> Text("• $e", fontSize = 12.sp, color = AiPalette.MutedText) }
                        Spacer(Modifier.height(4.dp))
                        Text(safety.disclaimer, fontSize = 11.sp, color = AiPalette.MutedText)
                    }
                }
            }
        }
    }
}

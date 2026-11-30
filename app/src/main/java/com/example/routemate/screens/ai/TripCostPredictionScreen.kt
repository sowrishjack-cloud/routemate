package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
fun TripCostPredictionScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var distanceStr by remember { mutableStateOf("350") }
    var ccStr by remember { mutableStateOf("350") }
    var ridersStr by remember { mutableStateOf("2") }
    var teamIdStr by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.predictTripCost(350.0, 350, 2, null)
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Trip Cost & Expense AI",
                subtitle = "Fuel, Toll, Food Prediction & Anomaly Check",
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
                    Text("Trip Parameters", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = distanceStr,
                            onValueChange = { distanceStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Distance (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ccStr,
                            onValueChange = { ccStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Bike CC") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ridersStr,
                            onValueChange = { ridersStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Riders") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = teamIdStr,
                            onValueChange = { teamIdStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Team ID (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.predictTripCost(
                                distanceKm = distanceStr.toDoubleOrNull() ?: 250.0,
                                cc = ccStr.toIntOrNull() ?: 350,
                                riders = ridersStr.toIntOrNull() ?: 2,
                                teamId = teamIdStr.toIntOrNull()
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Emerald),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Predict Trip Budget & Check Anomalies", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.costPredictionData?.let { cost ->
                item {
                    AiSectionCard {
                        val isReg = cost.modelMode == "linear_regression_calibrated"
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Estimated Group Total",
                                fontWeight = FontWeight.Bold,
                                color = AiPalette.DeepNavy,
                                modifier = Modifier.weight(1f)
                            )
                            AiPillBadge(
                                if (isReg) "Regression (${cost.historicalExpenseSamples})" else "Rule Baseline (${cost.historicalExpenseSamples})",
                                if (isReg) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                if (isReg) AiPalette.Emerald else AiPalette.Amber
                            )
                        }
                        Text("₹${cost.totalEstimatedCost.toInt()}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = AiPalette.OceanBlue)
                        Text("₹${cost.costPerRider.toInt()} per rider • ~${cost.estimatedDays} day(s) • Est. mileage ${cost.estimatedMileageKmpl} km/L", color = AiPalette.MutedText, fontSize = 12.sp)
                        HorizontalDivider()
                        CostLineRow("Fuel Estimate", cost.fuelCost)
                        CostLineRow("Highway Tolls & Permits", cost.tollCost)
                        CostLineRow("Food & Hydration", cost.foodCost)
                        CostLineRow("Stay & Misc", cost.otherCost)
                    }
                }

                if (cost.anomalies.isNotEmpty()) {
                    item {
                        AiSectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AiPalette.Amber)
                                Text("Flagged Expense Anomalies (${cost.anomalies.size})", fontWeight = FontWeight.Bold, color = AiPalette.Amber)
                            }
                            cost.anomalies.forEach { a ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AiPalette.Amber.copy(alpha = 0.10f)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text("${a.title} (${a.category}) • ₹${a.amount.toInt()}", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 13.sp)
                                        Text(a.explanation, color = AiPalette.MutedText, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CostLineRow(label: String, value: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = AiPalette.MutedText, fontSize = 13.sp)
        Text("₹${value.toInt()}", color = AiPalette.DeepNavy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

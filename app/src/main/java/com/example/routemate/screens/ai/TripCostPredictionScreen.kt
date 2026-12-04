package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
    var startingLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var travelDaysStr by remember { mutableStateOf("") }
    var mileageStr by remember { mutableStateOf("") }
    var fuelPriceStr by remember { mutableStateOf("") }
    var stayBudgetStr by remember { mutableStateOf("") }
    var foodBudgetStr by remember { mutableStateOf("") }
    var otherExpensesStr by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Trip Cost Calculator",
                subtitle = "Route-based fuel, stay, food & per-day estimate",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { AiFeedbackBanner(localError ?: state.errorMessage, state.actionSuccess) { localError = null; viewModel.clearFeedback() } }

            item {
                AiSectionCard {
                    Text("Trip & Budget Details", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)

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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Travel Days", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = travelDaysStr,
                                onValueChange = { travelDaysStr = it.filter { ch -> ch.isDigit() } },
                                placeholder = { Text("Enter number of days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mileage (km/l)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = mileageStr,
                                onValueChange = { mileageStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                placeholder = { Text("e.g. 32") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fuel Price (₹/L)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = fuelPriceStr,
                                onValueChange = { fuelPriceStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                placeholder = { Text("e.g. 103") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Accommodation Budget (₹)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = stayBudgetStr,
                                onValueChange = { stayBudgetStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                placeholder = { Text("Total stay ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Food Budget (₹)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = foodBudgetStr,
                                onValueChange = { foodBudgetStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                placeholder = { Text("Total food ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Other Expenses (₹)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            OutlinedTextField(
                                value = otherExpensesStr,
                                onValueChange = { otherExpensesStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                placeholder = { Text("Tolls / Misc ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val days = travelDaysStr.toIntOrNull()
                            val mileage = mileageStr.toDoubleOrNull()
                            val fuelPrice = fuelPriceStr.toDoubleOrNull()
                            if (startingLocation.isBlank() || destination.isBlank() || days == null || mileage == null || fuelPrice == null) {
                                localError = "Please enter starting location, destination, travel days, mileage, and fuel price."
                                return@Button
                            }
                            localError = null
                            viewModel.predictTripCost(
                                distanceKm = 0.0,
                                cc = 350,
                                riders = 1,
                                teamId = null,
                                fuelPrice = fuelPrice,
                                startingLocation = startingLocation,
                                destination = destination,
                                travelDays = days,
                                mileageKmpl = mileage,
                                accommodationBudget = stayBudgetStr.toDoubleOrNull() ?: 0.0,
                                foodBudget = foodBudgetStr.toDoubleOrNull() ?: 0.0,
                                otherExpenses = otherExpensesStr.toDoubleOrNull() ?: 0.0
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Emerald),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Calculate Trip Cost", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.costPredictionData?.let { cost ->
                item {
                    AiSectionCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Total Estimated Trip Cost",
                                fontWeight = FontWeight.Bold,
                                color = AiPalette.DeepNavy,
                                modifier = Modifier.weight(1f)
                            )
                            AiPillBadge(
                                "${cost.distanceKm.toInt()} km route",
                                AiPalette.Emerald.copy(alpha = 0.14f),
                                AiPalette.Emerald
                            )
                        }
                        Text("₹${cost.totalEstimatedCost.toInt()}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = AiPalette.OceanBlue)
                        Text(
                            "₹${cost.perDayCost.toInt()} per day • ${cost.estimatedDays} day(s) • Fuel needed: ${cost.fuelLitersRequired ?: 0.0} L",
                            color = AiPalette.MutedText,
                            fontSize = 12.sp
                        )
                        HorizontalDivider()
                        CostLineRow("Fuel Cost", cost.fuelCost)
                        CostLineRow("Food Cost", cost.foodCost)
                        CostLineRow("Accommodation Cost", cost.accommodationCost)
                        CostLineRow("Other Expenses", cost.otherCost)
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

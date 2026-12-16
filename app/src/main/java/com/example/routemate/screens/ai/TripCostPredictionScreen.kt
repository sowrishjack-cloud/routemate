package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    var ridersStr by remember { mutableStateOf("") }
    var mileageStr by remember { mutableStateOf("") }
    var fuelPriceStr by remember { mutableStateOf("") }
    var stayBudgetStr by remember { mutableStateOf("") }
    var foodBudgetStr by remember { mutableStateOf("") }
    var otherExpensesStr by remember { mutableStateOf("") }

    val triggerPrediction = {
        val daysVal = travelDaysStr.toIntOrNull()
        val mileageVal = mileageStr.toDoubleOrNull()
        val fuelPriceVal = fuelPriceStr.toDoubleOrNull()
        when {
            startingLocation.isBlank() || destination.isBlank() -> {
                viewModel.setValidationError("Please enter both starting location and destination.")
            }
            daysVal == null || daysVal <= 0 -> {
                viewModel.setValidationError("Please enter valid travel days (greater than 0).")
            }
            mileageVal == null || mileageVal <= 0.0 -> {
                viewModel.setValidationError("Please enter valid bike mileage (greater than 0).")
            }
            fuelPriceVal == null || fuelPriceVal <= 0.0 -> {
                viewModel.setValidationError("Please enter a valid fuel price (greater than 0).")
            }
            else -> {
                viewModel.predictTripCost(
                    distanceKm = 0.0,
                    cc = 350,
                    riders = ridersStr.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    teamId = null,
                    fuelPrice = fuelPriceVal,
                    startingLocation = startingLocation,
                    destination = destination,
                    travelDays = daysVal,
                    mileageKmpl = mileageVal,
                    accommodationBudget = stayBudgetStr.toDoubleOrNull() ?: 0.0,
                    foodBudget = foodBudgetStr.toDoubleOrNull() ?: 0.0,
                    otherExpenses = otherExpensesStr.toDoubleOrNull() ?: 0.0
                )
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Trip Cost Predictor",
                subtitle = "Route-based fuel, stay, food & per-rider budget",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AiFeedbackBanner(
                    errorMessage = state.errorMessage,
                    successMessage = state.actionSuccess,
                    onRetry = if (!state.isLoading) triggerPrediction else null,
                    onDismiss = { viewModel.clearFeedback() }
                )
            }

            item {
                AiSectionCard(title = "Trip Information", icon = Icons.Default.Route) {
                    AiLabeledInputField(
                        label = "Starting Location",
                        value = startingLocation,
                        onValueChange = { startingLocation = it },
                        placeholder = "Enter starting location",
                        leadingIcon = Icons.Default.MyLocation,
                        required = true
                    )
                    AiLabeledInputField(
                        label = "Destination",
                        value = destination,
                        onValueChange = { destination = it },
                        placeholder = "Enter destination",
                        leadingIcon = Icons.Default.LocationOn,
                        required = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AiLabeledInputField(
                            label = "Travel Days",
                            value = travelDaysStr,
                            onValueChange = { travelDaysStr = it.filter { ch -> ch.isDigit() } },
                            placeholder = "Number of days",
                            leadingIcon = Icons.Default.Timelapse,
                            required = true,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        AiLabeledInputField(
                            label = "Riders",
                            value = ridersStr,
                            onValueChange = { ridersStr = it.filter { ch -> ch.isDigit() } },
                            placeholder = "Rider count",
                            leadingIcon = Icons.Default.Groups,
                            optionalLabel = true,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                AiSectionCard(title = "Fuel & Mileage", icon = Icons.Default.LocalGasStation) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AiLabeledInputField(
                            label = "Bike Mileage (km/L)",
                            value = mileageStr,
                            onValueChange = { mileageStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            placeholder = "Enter mileage",
                            leadingIcon = Icons.Default.Speed,
                            required = true,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                        AiLabeledInputField(
                            label = "Fuel Price (₹/L)",
                            value = fuelPriceStr,
                            onValueChange = { fuelPriceStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            placeholder = "Enter petrol price",
                            leadingIcon = Icons.Default.CurrencyRupee,
                            required = true,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                AiSectionCard(title = "Stay, Food & Extras", icon = Icons.Default.AccountBalanceWallet) {
                    AiLabeledInputField(
                        label = "Accommodation Budget (₹)",
                        value = stayBudgetStr,
                        onValueChange = { stayBudgetStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        placeholder = "Enter total stay budget",
                        leadingIcon = Icons.Default.Hotel,
                        optionalLabel = true,
                        keyboardType = KeyboardType.Decimal
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AiLabeledInputField(
                            label = "Food Budget (₹)",
                            value = foodBudgetStr,
                            onValueChange = { foodBudgetStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            placeholder = "Total food ₹",
                            leadingIcon = Icons.Default.Restaurant,
                            optionalLabel = true,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                        AiLabeledInputField(
                            label = "Tolls / Extras (₹)",
                            value = otherExpensesStr,
                            onValueChange = { otherExpensesStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            placeholder = "Tolls / Misc ₹",
                            leadingIcon = Icons.Default.ReceiptLong,
                            optionalLabel = true,
                            keyboardType = KeyboardType.Decimal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                AiPrimaryActionButton(
                    text = "Predict Trip Cost",
                    icon = Icons.Default.CurrencyRupee,
                    isLoading = state.isLoading,
                    enabled = !state.isLoading,
                    onClick = triggerPrediction
                )
            }

            state.costPredictionData?.let { cost ->
                item {
                    AiSectionCard(title = "Estimated Trip Budget", icon = Icons.Default.Analytics) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "₹${cost.totalEstimatedCost.toInt()}",
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AiPalette.OceanBlue
                            )
                            AiPillBadge(
                                "${cost.distanceKm.toInt()} km route",
                                AiPalette.Emerald.copy(alpha = 0.14f),
                                AiPalette.Emerald
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiResultMetricTile("Per Day", "₹${cost.perDayCost.toInt()}", Modifier.weight(1f))
                            AiResultMetricTile("Duration", "${cost.estimatedDays} day(s)", Modifier.weight(1f))
                            AiResultMetricTile("Fuel Needed", "${cost.fuelLitersRequired ?: 0.0} L", Modifier.weight(1f))
                        }
                        HorizontalDivider(color = AiPalette.CardBorder)
                        CostLineRow("Fuel Cost", cost.fuelCost)
                        CostLineRow("Food Cost", cost.foodCost)
                        CostLineRow("Accommodation Cost", cost.accommodationCost)
                        CostLineRow("Tolls & Other Expenses", cost.otherCost)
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

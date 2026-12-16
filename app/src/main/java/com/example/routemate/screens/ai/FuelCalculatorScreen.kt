package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

private fun sanitizeDecimalInput(raw: String): String {
    val normalized = raw.replace(',', '.')
    val sb = StringBuilder()
    var hasDot = false
    for (ch in normalized) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !hasDot) {
            hasDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

@Composable
fun FuelCalculatorScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var startLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var distanceKm by remember { mutableStateOf("") }
    var motorcycleModel by remember { mutableStateOf("") }
    var mileage by remember { mutableStateOf("") }
    var petrolPrice by remember { mutableStateOf("") }
    var riders by remember { mutableStateOf("") }

    val triggerCalculation = {
        val distVal = distanceKm.toDoubleOrNull()
        val mileageVal = mileage.toDoubleOrNull()
        val petrolVal = petrolPrice.toDoubleOrNull()
        val ridersVal = riders.toIntOrNull()?.coerceAtLeast(1) ?: 1

        when {
            (distVal == null || distVal <= 0.0) && (startLocation.isBlank() || destination.isBlank()) -> {
                viewModel.setValidationError("Enter Total Distance (km) or both Starting Location and Destination.")
            }
            mileageVal == null || mileageVal <= 0.0 -> {
                viewModel.setValidationError("Enter a valid Bike Mileage (km/L) greater than 0.")
            }
            petrolVal == null || petrolVal <= 0.0 -> {
                viewModel.setValidationError("Enter a valid Petrol Price (₹/L) greater than 0.")
            }
            else -> {
                viewModel.calculateFuel(
                    startLocation = startLocation,
                    destination = destination,
                    distanceKm = distVal,
                    motorcycleModel = motorcycleModel,
                    mileageKmPerL = mileageVal,
                    petrolPrice = petrolVal,
                    riders = ridersVal
                )
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Fuel Calculator",
                subtitle = "Calculate fuel required, petrol cost & stops",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AiFeedbackBanner(
                    errorMessage = state.errorMessage,
                    successMessage = state.actionSuccess,
                    onRetry = if (!state.isLoading) triggerCalculation else null,
                    onDismiss = { viewModel.clearFeedback() }
                )
            }

            item {
                AiSectionCard(title = "Route & Distance", icon = Icons.Default.Route) {
                    AiLabeledInputField(
                        label = "Total Distance (km)",
                        value = distanceKm,
                        onValueChange = { distanceKm = sanitizeDecimalInput(it) },
                        placeholder = "Enter distance in km (or enter locations below)",
                        leadingIcon = Icons.Default.Straighten,
                        optionalLabel = true,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiLabeledInputField(
                        label = "Starting Location",
                        value = startLocation,
                        onValueChange = { startLocation = it },
                        placeholder = "Enter starting location",
                        leadingIcon = Icons.Default.MyLocation,
                        optionalLabel = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiLabeledInputField(
                        label = "Destination",
                        value = destination,
                        onValueChange = { destination = it },
                        placeholder = "Enter your destination",
                        leadingIcon = Icons.Default.LocationOn,
                        optionalLabel = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                AiSectionCard(title = "Motorcycle & Fuel Details", icon = Icons.Default.TwoWheeler) {
                    AiLabeledInputField(
                        label = "Motorcycle Model",
                        value = motorcycleModel,
                        onValueChange = { motorcycleModel = it },
                        placeholder = "Enter motorcycle model",
                        leadingIcon = Icons.Default.TwoWheeler,
                        optionalLabel = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiLabeledInputField(
                        label = "Bike Mileage (km/L)",
                        value = mileage,
                        onValueChange = { mileage = sanitizeDecimalInput(it) },
                        placeholder = "Enter mileage (e.g. 25)",
                        leadingIcon = Icons.Default.Speed,
                        required = true,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiLabeledInputField(
                        label = "Petrol Price (₹/L)",
                        value = petrolPrice,
                        onValueChange = { petrolPrice = sanitizeDecimalInput(it) },
                        placeholder = "Enter petrol price (e.g. 102.50)",
                        leadingIcon = Icons.Default.LocalGasStation,
                        required = true,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiLabeledInputField(
                        label = "Number of Riders",
                        value = riders,
                        onValueChange = { riders = it.filter { c -> c.isDigit() } },
                        placeholder = "Enter rider count (default 1)",
                        leadingIcon = Icons.Default.Groups,
                        optionalLabel = true,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                AiPrimaryActionButton(
                    text = "Calculate Fuel",
                    icon = Icons.Default.LocalGasStation,
                    isLoading = state.isLoading,
                    enabled = !state.isLoading,
                    onClick = triggerCalculation
                )
            }

            state.fuelCalculatorData?.let { res ->
                item {
                    val routeTitle = if (res.startLocation.isNotBlank() && res.destination.isNotBlank()) {
                        "${res.startLocation} → ${res.destination}"
                    } else {
                        "Fuel Calculation Result"
                    }
                    AiSectionCard(title = routeTitle, icon = Icons.Default.LocalGasStation) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "₹${res.perRiderFuelCost}",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AiPalette.OceanBlue
                            )
                            Text("Estimated Fuel Cost Per Rider", fontSize = 12.sp, color = AiPalette.MutedText)
                            AiPillBadge(
                                text = if (res.distanceSource == "osrm_route") "OSRM Route Distance" else "Entered Distance",
                                bgColor = AiPalette.OceanBlue.copy(alpha = 0.14f),
                                textColor = AiPalette.OceanBlue
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiResultMetricTile("Distance", "${res.distanceKm} km", Modifier.weight(1f))
                            AiResultMetricTile("Fuel Required", "${res.fuelRequiredLitres} L", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiResultMetricTile(
                                "Fuel Stops",
                                if (res.estimatedFuelStops > 0) "${res.estimatedFuelStops} stop(s)" else "Non-stop",
                                Modifier.weight(1f)
                            )
                            AiResultMetricTile("Petrol Price", "₹${res.petrolPrice}/L", Modifier.weight(1f))
                        }

                        if (res.riders > 1) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AiResultMetricTile("Group Fuel (${res.riders})", "${res.groupFuelLitres} L", Modifier.weight(1f))
                                AiResultMetricTile("Group Fuel Cost", "₹${res.groupTotalFuelCost}", Modifier.weight(1f), valueColor = AiPalette.Emerald)
                            }
                        }

                        Surface(shape = RoundedCornerShape(12.dp), color = AiPalette.IceBg) {
                            Text(
                                text = res.explanation,
                                modifier = Modifier.padding(12.dp),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = AiPalette.DeepNavy
                            )
                        }
                    }
                }
            }
        }
    }
}

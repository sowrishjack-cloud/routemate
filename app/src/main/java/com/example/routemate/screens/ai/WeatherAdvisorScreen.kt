package com.example.routemate.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun WeatherAdvisorScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var startLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var travelDate by remember { mutableStateOf("") }
    var departureTime by remember { mutableStateOf("") }

    val triggerAnalysis = {
        when {
            destination.isBlank() -> {
                viewModel.setValidationError("Please enter a destination.")
            }
            travelDate.isBlank() -> {
                viewModel.setValidationError("Please select a travel date.")
            }
            else -> {
                viewModel.loadWeatherAdvisor(startLocation, destination, travelDate, departureTime)
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Weather Prediction & Travel Advisor",
                subtitle = "Find suitable travel days with weather predictions and smart riding advice.",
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
                    onRetry = if (!state.isLoading) triggerAnalysis else null,
                    onDismiss = { viewModel.clearFeedback() }
                )
            }

            item {
                AiSectionCard(title = "Trip Information", icon = Icons.Default.LocationOn) {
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
                        placeholder = "Enter destination",
                        leadingIcon = Icons.Default.LocationOn,
                        required = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                AiSectionCard(title = "Schedule & Departure", icon = Icons.Default.CalendarMonth) {
                    AiDatePickerField(
                        label = "Travel Date",
                        selectedDate = travelDate,
                        onDateSelected = { travelDate = it },
                        placeholder = "Select travel date",
                        required = true
                    )
                    AiTimePickerField(
                        label = "Departure Time",
                        selectedTime = departureTime,
                        onTimeSelected = { departureTime = it },
                        placeholder = "Select departure time",
                        optionalLabel = true
                    )
                }
            }

            item {
                AiPrimaryActionButton(
                    text = "Analyse Weather",
                    icon = Icons.Default.WbSunny,
                    isLoading = state.isLoading,
                    enabled = !state.isLoading,
                    onClick = triggerAnalysis
                )
            }

            state.weatherAdvisorData?.let { weather ->
                item {
                    val suitColor = when {
                        !weather.forecastAvailable -> AiPalette.Amber
                        weather.riskLevel == "High" -> AiPalette.Danger
                        weather.riskLevel == "Moderate" -> AiPalette.Amber
                        else -> AiPalette.Emerald
                    }
                    val weatherIcon = when {
                        !weather.forecastAvailable -> Icons.Default.EventBusy
                        weather.rainProbabilityMax >= 50 -> Icons.Default.Umbrella
                        weather.windSpeedMaxKmh >= 35 -> Icons.Default.Air
                        else -> Icons.Default.WbSunny
                    }

                    AiSectionCard(title = "Weather Prediction Result", icon = weatherIcon) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = weather.destination,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = AiPalette.DeepNavy,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Travel Date: ${weather.travelDate}",
                                fontSize = 12.sp,
                                color = AiPalette.MutedText,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Surface(
                                color = suitColor.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, suitColor.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = weather.travelSuitability.ifBlank { weather.riskLevel },
                                    color = suitColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (!weather.forecastAvailable) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AiPalette.Amber.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, AiPalette.Amber.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Daily Forecast Not Yet Available", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AiPalette.Amber)
                                    Text(weather.summary, fontSize = 12.sp, color = AiPalette.DeepNavy, lineHeight = 18.sp)
                                    if (weather.historicalGuidance.isNotBlank()) {
                                        Text(weather.historicalGuidance, fontSize = 12.sp, color = AiPalette.MutedText, lineHeight = 17.sp)
                                    }
                                }
                            }
                        } else {
                            if (weather.weatherCondition.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(10.dp), color = AiPalette.IceBg, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(weatherIcon, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Condition: ${weather.weatherCondition}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = AiPalette.DeepNavy,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AiResultMetricTile("Temperature", "${weather.tempMinC}° – ${weather.tempMaxC}°C", Modifier.weight(1f))
                                AiResultMetricTile("Rain Chance", "${weather.rainProbabilityMax}%", Modifier.weight(1f))
                                AiResultMetricTile("Wind Speed", "${weather.windSpeedMaxKmh} km/h", Modifier.weight(1f))
                            }
                            Text(weather.summary, fontSize = 13.sp, color = AiPalette.DeepNavy, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                        }

                        if (weather.alternativeSuggestion.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AiPalette.OceanBlue.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, AiPalette.OceanBlue.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = weather.alternativeSuggestion,
                                        fontSize = 12.sp,
                                        color = AiPalette.DeepNavy,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (weather.precautions.isNotEmpty()) {
                    item {
                        AiSectionCard(title = "Recommended Precautions", icon = Icons.Default.HealthAndSafety) {
                            weather.precautions.forEach { tip ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiPalette.OceanBlue, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                    Text(tip, fontSize = 13.sp, color = AiPalette.DeepNavy, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (weather.departureWindows.isNotEmpty()) {
                    item {
                        AiSectionCard(title = "Suggested Departure Windows", icon = Icons.Default.Schedule) {
                            weather.departureWindows.forEach { w ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (w.recommended) AiPalette.Emerald.copy(alpha = 0.10f) else AiPalette.InputBg,
                                    border = BorderStroke(1.dp, if (w.recommended) AiPalette.Emerald.copy(alpha = 0.35f) else AiPalette.CardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(w.window, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AiPalette.DeepNavy)
                                            Text("${w.tempC}°C  •  Rain ${w.rainProbability}%  •  Wind ${w.windKmh} km/h", fontSize = 12.sp, color = AiPalette.MutedText)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        AiPillBadge(
                                            text = if (w.recommended) "Suitable" else "Caution",
                                            bgColor = (if (w.recommended) AiPalette.Emerald else AiPalette.Amber).copy(alpha = 0.16f),
                                            textColor = if (w.recommended) AiPalette.Emerald else AiPalette.Amber
                                        )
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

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun BestSeasonScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var destination by remember { mutableStateOf("") }
    var preferredMonth by remember { mutableStateOf("") }
    var durationDays by remember { mutableStateOf("") }
    var startLocation by remember { mutableStateOf("") }

    val triggerAnalysis = {
        val daysVal = durationDays.toIntOrNull()
        when {
            destination.isBlank() -> {
                viewModel.setValidationError("Please enter a destination.")
            }
            daysVal == null || daysVal <= 0 -> {
                viewModel.setValidationError("Please enter a valid number of travel days (greater than 0).")
            }
            else -> {
                viewModel.loadBestSeason(
                    destination = destination,
                    preferredMonth = preferredMonth,
                    durationDays = daysVal,
                    startLocation = startLocation
                )
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Best Season to Travel",
                subtitle = "Discover the ideal time to explore your destination.",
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
                        label = "Destination",
                        value = destination,
                        onValueChange = { destination = it },
                        placeholder = "Enter destination",
                        leadingIcon = Icons.Default.LocationOn,
                        required = true,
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
                }
            }

            item {
                AiSectionCard(title = "Travel Preferences", icon = Icons.Default.CalendarMonth) {
                    AiMonthPickerField(
                        label = "Preferred Month",
                        selectedMonth = preferredMonth,
                        onMonthSelected = { preferredMonth = it },
                        placeholder = "Select travel month",
                        optionalLabel = true
                    )
                    AiLabeledInputField(
                        label = "Number of Travel Days",
                        value = durationDays,
                        onValueChange = { durationDays = it.filter { c -> c.isDigit() } },
                        placeholder = "Enter number of days",
                        leadingIcon = Icons.Default.Timelapse,
                        required = true,
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                AiPrimaryActionButton(
                    text = "Find Best Travel Season",
                    icon = Icons.Default.CalendarMonth,
                    isLoading = state.isLoading,
                    enabled = !state.isLoading,
                    onClick = triggerAnalysis
                )
            }

            state.bestSeasonData?.let { res ->
                item {
                    AiSectionCard(title = "Recommended Travel Season • ${res.destination}", icon = Icons.Default.Insights) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiResultMetricTile("Recommended Season", res.recommendedWindow, Modifier.fillMaxWidth(), valueColor = AiPalette.Emerald)
                            if (res.lessSuitableMonths.isNotBlank()) {
                                AiResultMetricTile("Months to Avoid", res.lessSuitableMonths, Modifier.fillMaxWidth(), valueColor = AiPalette.Danger)
                            }
                        }

                        if (res.isHighAltitude || res.altitudeMeters > 0) {
                            Surface(shape = RoundedCornerShape(10.dp), color = AiPalette.Amber.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Terrain, contentDescription = null, tint = AiPalette.Amber, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (res.altitudeMeters > 0) "High-Altitude Destination (${res.altitudeMeters}m)" else "High-Altitude Mountain Consideration",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AiPalette.DeepNavy,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Text(res.historicalSummary, fontSize = 13.sp, color = AiPalette.DeepNavy, lineHeight = 19.sp, fontWeight = FontWeight.Medium)

                        if (res.temperaturePattern.isNotBlank()) {
                            AiResultMetricTile("Temperature Patterns", res.temperaturePattern, Modifier.fillMaxWidth())
                        }
                        if (res.rainfallPattern.isNotBlank()) {
                            AiResultMetricTile("Rainfall Patterns", res.rainfallPattern, Modifier.fillMaxWidth())
                        }

                        Surface(shape = RoundedCornerShape(12.dp), color = AiPalette.IceBg, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = res.monsoonAndTerrainNotes,
                                modifier = Modifier.padding(12.dp),
                                fontSize = 12.sp,
                                color = AiPalette.DeepNavy,
                                lineHeight = 18.sp
                            )
                        }

                        Text(res.disclaimer, fontSize = 11.sp, color = AiPalette.MutedText, lineHeight = 16.sp)
                    }
                }

                if (res.monthComparison.isNotEmpty()) {
                    item {
                        AiSectionCard(title = "Month-by-Month Travel Guide (12 Months)", icon = Icons.Default.GridView) {
                            res.monthComparison.forEach { m ->
                                val (fg, bg) = when {
                                    m.rating.contains("Recommended", ignoreCase = true) || m.rating.contains("Best", ignoreCase = true) ->
                                        AiPalette.Emerald to AiPalette.Emerald.copy(alpha = 0.10f)
                                    m.rating.contains("Avoid", ignoreCase = true) || m.rating.contains("Less", ignoreCase = true) ->
                                        AiPalette.Danger to AiPalette.Danger.copy(alpha = 0.09f)
                                    else ->
                                        AiPalette.Amber to AiPalette.Amber.copy(alpha = 0.10f)
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.30f))
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(m.month, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.DeepNavy)
                                            AiPillBadge(m.rating, fg.copy(alpha = 0.18f), fg)
                                        }
                                        if (m.explanation.isNotBlank()) {
                                            Text(m.explanation, fontSize = 12.sp, color = AiPalette.MutedText, lineHeight = 16.sp)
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
}

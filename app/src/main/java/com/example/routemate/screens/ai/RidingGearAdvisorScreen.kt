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

@Composable
fun RidingGearAdvisorScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var destination by remember { mutableStateOf("") }
    var travelMonth by remember { mutableStateOf("") }
    var durationDays by remember { mutableStateOf("") }
    var terrain by remember { mutableStateOf("") }
    var expectedWeather by remember { mutableStateOf("") }
    var experience by remember { mutableStateOf("") }

    val terrainOptions = listOf(
        AiOptionItem("Highway", "Highway", Icons.Default.AddRoad),
        AiOptionItem("Mountain", "Mountain", Icons.Default.Terrain),
        AiOptionItem("City", "City", Icons.Default.LocationCity),
        AiOptionItem("Mixed", "Mixed", Icons.Default.AltRoute)
    )
    val weatherOptions = listOf(
        AiOptionItem("Hot", "Hot", Icons.Default.WbSunny),
        AiOptionItem("Cold", "Cold", Icons.Default.AcUnit),
        AiOptionItem("Rainy", "Rainy", Icons.Default.Umbrella),
        AiOptionItem("Mixed", "Mixed", Icons.Default.CloudQueue)
    )
    val experienceOptions = listOf(
        AiOptionItem("Beginner", "Beginner", Icons.Default.LooksOne),
        AiOptionItem("Intermediate", "Intermediate", Icons.Default.TrendingUp),
        AiOptionItem("Experienced", "Experienced", Icons.Default.MilitaryTech)
    )

    val triggerAdvice = {
        val daysVal = durationDays.toIntOrNull()
        when {
            destination.isBlank() -> {
                viewModel.setValidationError("Please enter a destination.")
            }
            travelMonth.isBlank() -> {
                viewModel.setValidationError("Please select a travel month.")
            }
            daysVal == null || daysVal <= 0 -> {
                viewModel.setValidationError("Please enter valid travel days (greater than 0).")
            }
            terrain.isBlank() || expectedWeather.isBlank() || experience.isBlank() -> {
                viewModel.setValidationError("Please select terrain, expected weather, and riding experience.")
            }
            else -> {
                viewModel.loadGearAdvisor(
                    destination = destination,
                    travelMonth = travelMonth,
                    durationDays = daysVal,
                    terrain = terrain,
                    expectedWeather = expectedWeather,
                    ridingExperience = experience
                )
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Riding Gear Advisor",
                subtitle = "Get the right riding gear for your journey.",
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
                    onRetry = if (!state.isLoading) triggerAdvice else null,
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
                        required = true
                    )
                    AiMonthPickerField(
                        label = "Travel Month",
                        selectedMonth = travelMonth,
                        onMonthSelected = { travelMonth = it },
                        placeholder = "Select travel month",
                        required = true
                    )
                    AiLabeledInputField(
                        label = "Number of Travel Days",
                        value = durationDays,
                        onValueChange = { durationDays = it.filter { c -> c.isDigit() } },
                        placeholder = "Enter number of days",
                        leadingIcon = Icons.Default.Timelapse,
                        required = true,
                        keyboardType = KeyboardType.Number
                    )
                }
            }

            item {
                AiSectionCard(title = "Travel Conditions", icon = Icons.Default.Terrain) {
                    AiSelectableOptionGrid(
                        label = "Terrain Type",
                        options = terrainOptions,
                        selectedValue = terrain,
                        onSelect = { terrain = it },
                        required = true,
                        columns = 2
                    )
                    AiSelectableOptionGrid(
                        label = "Expected Weather",
                        options = weatherOptions,
                        selectedValue = expectedWeather,
                        onSelect = { expectedWeather = it },
                        required = true,
                        columns = 2
                    )
                }
            }

            item {
                AiSectionCard(title = "Rider Information", icon = Icons.Default.Person) {
                    AiSelectableOptionGrid(
                        label = "Riding Experience",
                        options = experienceOptions,
                        selectedValue = experience,
                        onSelect = { experience = it },
                        required = true,
                        columns = 1
                    )
                }
            }

            item {
                AiPrimaryActionButton(
                    text = "Get Gear Recommendations",
                    icon = Icons.Default.Shield,
                    isLoading = state.isLoading,
                    enabled = !state.isLoading,
                    onClick = triggerAdvice
                )
            }

            state.gearAdvisorData?.let { res ->
                val groups = listOf(
                    "Essential Gear" to Icons.Default.VerifiedUser,
                    "Weather-Specific Gear" to Icons.Default.Umbrella,
                    "Recommended Accessories" to Icons.Default.Build
                )
                groups.forEach { (groupName, groupIcon) ->
                    val itemsInGroup = res.recommendedGear.filter { it.group.equals(groupName, ignoreCase = true) }
                    if (itemsInGroup.isNotEmpty()) {
                        item {
                            AiSectionCard(title = groupName, icon = groupIcon) {
                                itemsInGroup.forEachIndexed { idx, gear ->
                                    if (idx > 0) HorizontalDivider(color = AiPalette.CardBorder)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(gear.item, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.DeepNavy, modifier = Modifier.weight(1f))
                                            Spacer(Modifier.width(8.dp))
                                            AiPillBadge(gear.category, AiPalette.OceanBlue.copy(alpha = 0.14f), AiPalette.OceanBlue)
                                        }
                                        Text(gear.reason, fontSize = 12.sp, color = AiPalette.MutedText, lineHeight = 17.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = AiPalette.IceBg) {
                        Text(
                            text = res.safetyDisclaimer,
                            modifier = Modifier.padding(12.dp),
                            fontSize = 11.sp,
                            color = AiPalette.MutedText,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

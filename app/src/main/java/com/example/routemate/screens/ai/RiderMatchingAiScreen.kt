package com.example.routemate.screens.ai

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
fun RiderMatchingAiScreen(
    onBack: () -> Unit,
    onOpenRidersTab: () -> Unit = {},
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var destination by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    var travelDate by remember { mutableStateOf("") }
    var experience by remember { mutableStateOf("") }
    var ridingStyle by remember { mutableStateOf("") }
    var ridingPace by remember { mutableStateOf("") }
    var motorcycleCc by remember { mutableStateOf("") }
    var additionalPrefs by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var hasAnalysed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.clearCompatibility()
    }

    val runModel = {
        val cleanDest = destination.trim()
        val parsedBudget = budget.trim().toDoubleOrNull()
        when {
            cleanDest.isEmpty() -> {
                validationError = "Please enter a destination to analyse rider compatibility."
            }
            parsedBudget == null || parsedBudget <= 0.0 -> {
                validationError = "Please enter a valid max trip budget (greater than ₹0)."
            }
            else -> {
                validationError = null
                hasAnalysed = true
                viewModel.loadCompatibility(
                    destination = cleanDest,
                    travelDate = travelDate.trim().takeIf { it.isNotEmpty() },
                    budget = parsedBudget,
                    experience = experience.takeIf { it.isNotBlank() },
                    ridingStyle = ridingStyle.takeIf { it.isNotBlank() },
                    ridingPace = ridingPace.takeIf { it.isNotBlank() },
                    motorcycleCc = motorcycleCc.toIntOrNull(),
                    additionalPreferences = additionalPrefs.trim().takeIf { it.isNotEmpty() }
                )
            }
        }
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Rider Trust & Compatibility",
                subtitle = "Compare riding pace, reliability & compatibility",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AiFeedbackBanner(
                    errorMessage = validationError ?: state.errorMessage,
                    successMessage = state.actionSuccess,
                    onRetry = { runModel() },
                    onDismiss = {
                        validationError = null
                        viewModel.clearFeedback()
                    }
                )
            }

            item {
                AiSectionCard(title = "Travel Preferences", icon = Icons.Default.Tune) {
                    AiLabeledInputField(
                        label = "Destination",
                        value = destination,
                        onValueChange = {
                            destination = it
                            validationError = null
                            hasAnalysed = false
                            viewModel.clearCompatibility()
                        },
                        placeholder = "e.g. Ooty, Ladakh, Goa",
                        leadingIcon = Icons.Default.LocationOn,
                        required = true
                    )
                    AiLabeledInputField(
                        label = "Maximum Budget (₹)",
                        value = budget,
                        onValueChange = {
                            budget = it.filter { c -> c.isDigit() }
                            validationError = null
                        },
                        placeholder = "e.g. 5000",
                        leadingIcon = Icons.Default.CurrencyRupee,
                        required = true,
                        keyboardType = KeyboardType.Number
                    )
                    AiLabeledInputField(
                        label = "Travel Date",
                        value = travelDate,
                        onValueChange = { travelDate = it },
                        placeholder = "e.g. Dec 20 - 22, 2026",
                        leadingIcon = Icons.Default.CalendarMonth,
                        optionalLabel = true
                    )
                    CompatChipSelector(
                        label = "Riding Experience",
                        options = listOf("Beginner", "Intermediate", "Experienced"),
                        selected = experience,
                        onSelect = { experience = if (experience == it) "" else it }
                    )
                    CompatChipSelector(
                        label = "Preferred Riding Style",
                        options = listOf("Relaxed", "Moderate", "Adventure"),
                        selected = ridingStyle,
                        onSelect = { ridingStyle = if (ridingStyle == it) "" else it }
                    )
                    CompatChipSelector(
                        label = "Preferred Riding Pace",
                        options = listOf("Slow", "Moderate", "Fast"),
                        selected = ridingPace,
                        onSelect = { ridingPace = if (ridingPace == it) "" else it }
                    )
                    AiLabeledInputField(
                        label = "Bike Engine Capacity (CC)",
                        value = motorcycleCc,
                        onValueChange = { motorcycleCc = it.filter { c -> c.isDigit() }.take(4) },
                        placeholder = "e.g. 350",
                        leadingIcon = Icons.Default.TwoWheeler,
                        optionalLabel = true,
                        keyboardType = KeyboardType.Number
                    )
                    AiLabeledInputField(
                        label = "Additional Preferences",
                        value = additionalPrefs,
                        onValueChange = { additionalPrefs = it },
                        placeholder = "Describe preferred riding partner traits...",
                        leadingIcon = Icons.Default.Notes,
                        optionalLabel = true
                    )
                    AiPrimaryActionButton(
                        text = "Analyse Compatibility",
                        icon = Icons.Default.Hub,
                        isLoading = state.isLoading,
                        enabled = true,
                        onClick = { runModel() }
                    )
                }
            }

            if (!hasAnalysed || state.compatibilityData == null) {
                if (!state.isLoading) {
                    item {
                        AiSectionCard(title = "Ready to Analyse", icon = Icons.Default.PersonSearch) {
                            Text(
                                text = "Enter your travel preferences to discover riders travelling to the same destination.",
                                color = AiPalette.MutedText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                val resp = state.compatibilityData!!
                item {
                    AiSectionCard(title = "Matching Diagnostics", icon = Icons.Default.Psychology) {
                        val isMl = resp.modelInfo.modelMode == "logistic_regression"
                        val modeLabel = when (resp.modelInfo.modelMode) {
                            "logistic_regression" -> "Logistic Regression"
                            "transparent_weighted_comparison" -> "Weighted Comparison"
                            else -> "Rule-Based Fallback"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Algorithm: ${resp.modelInfo.algorithm}", color = AiPalette.MutedText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            AiPillBadge(
                                modeLabel,
                                if (isMl) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.OceanBlue.copy(alpha = 0.14f),
                                if (isMl) AiPalette.Emerald else AiPalette.OceanBlue
                            )
                        }
                        if (resp.modelInfo.reason.isNotBlank()) {
                            Text(resp.modelInfo.reason, color = AiPalette.MutedText, fontSize = 11.sp)
                        }
                    }
                }

                if (resp.matches.isEmpty()) {
                    item {
                        AiSectionCard(title = "No Rider Match Found", icon = Icons.Default.PersonSearch) {
                            Text(
                                "No registered riders or teams currently match your selected destination and travel preferences. Try another destination or adjust your preferences.",
                                color = AiPalette.MutedText,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(resp.matches) { match ->
                        AiSectionCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                com.example.routemate.components.RiderAvatar(
                                    name = match.fullName,
                                    avatarUrl = match.avatarUrl,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(match.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AiPalette.DeepNavy)
                                        if (match.isVerified) {
                                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = AiPalette.OceanBlue, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        "${match.motorcycle}${if (match.motorcycleCc > 0) " (${match.motorcycleCc}cc)" else ""} • ${match.city.ifBlank { "Location not set" }}",
                                        color = AiPalette.MutedText,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "${match.experience.ifBlank { "Experience not set" }} • ${if (match.budget > 0) "Budget ₹${match.budget}" else "Budget not set"}",
                                        color = AiPalette.MutedText,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        "Destination: ${match.destination.ifBlank { "Not specified" }}${if (match.travelDate.isNotBlank()) " • ${match.travelDate}" else ""}",
                                        color = AiPalette.OceanBlue,
                                        fontSize = 11.sp
                                    )
                                }
                                AiPillBadge(
                                    "${match.compatibilityPercentage}% Match",
                                    AiPalette.Emerald.copy(alpha = 0.14f),
                                    AiPalette.Emerald
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (match.compatibilityPercentage / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = AiPalette.Emerald,
                                trackColor = AiPalette.OceanBlue.copy(alpha = 0.12f)
                            )
                            if (match.hasSufficientTrustHistory && match.behaviourScore != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Trust: ${match.behaviourScore}% • ${match.trustStatus}",
                                        fontSize = 12.sp,
                                        color = AiPalette.OceanBlue,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${match.feedbackCount} reviews",
                                        fontSize = 11.sp,
                                        color = AiPalette.MutedText
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (match.behaviourScore / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(5.dp),
                                    color = AiPalette.OceanBlue,
                                    trackColor = AiPalette.OceanBlue.copy(alpha = 0.12f)
                                )
                            } else {
                                Text(
                                    text = "Trust: New Rider – Not Enough Feedback",
                                    fontSize = 11.sp,
                                    color = AiPalette.Amber,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (match.explanation.isNotBlank()) {
                                Text(match.explanation, fontSize = 12.sp, color = AiPalette.MutedText)
                            }
                            match.matchingPreferences.forEach { reason ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiPalette.Emerald, modifier = Modifier.size(14.dp))
                                    Text(reason, fontSize = 12.sp, color = AiPalette.DeepNavy)
                                }
                            }
                            match.differences.forEach { diff ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = AiPalette.Amber, modifier = Modifier.size(14.dp))
                                    Text(diff, fontSize = 12.sp, color = AiPalette.Amber)
                                }
                            }
                            match.potentialChallenges.forEach { ch ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AiPalette.Danger, modifier = Modifier.size(14.dp))
                                    Text(ch, fontSize = 12.sp, color = AiPalette.Danger)
                                }
                            }
                            if (match.missingInfo.isNotEmpty()) {
                                Text(
                                    text = "Missing profile info (not penalised): ${match.missingInfo.joinToString(", ")}",
                                    fontSize = 11.sp,
                                    color = AiPalette.MutedText
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenRidersTab,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Connect in Riders Screen", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatChipSelector(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label (Optional)",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = AiPalette.MutedText
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                FilterChip(
                    selected = selected == opt,
                    onClick = { onSelect(opt) },
                    label = { Text(opt, fontSize = 12.sp) }
                )
            }
        }
    }
}

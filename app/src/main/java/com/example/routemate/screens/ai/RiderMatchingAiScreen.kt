package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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

    LaunchedEffect(Unit) {
        viewModel.loadCompatibility()
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Learned Rider Matching",
                subtitle = "Logistic Regression + Cold-Start Fallback",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AiFeedbackBanner(state.errorMessage, state.actionSuccess) { viewModel.clearFeedback() }
            }

            item {
                AiSectionCard {
                    Text("Filter & Compute Compatibility", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it },
                            label = { Text("Destination") },
                            placeholder = { Text("e.g. Ooty") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = budget,
                            onValueChange = { budget = it.filter { c -> c.isDigit() } },
                            label = { Text("Max ₹") },
                            placeholder = { Text("5000") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Button(
                        onClick = { viewModel.loadCompatibility(destination, null, budget.toDoubleOrNull()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1764C0)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Run Compatibility Model", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            state.compatibilityData?.let { resp ->
                item {
                    AiSectionCard {
                        val isMl = resp.modelInfo.modelMode == "logistic_regression"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Model Diagnostics",
                                fontWeight = FontWeight.Bold,
                                color = AiPalette.DeepNavy,
                                modifier = Modifier.weight(1f)
                            )
                            AiPillBadge(
                                if (isMl) "Logistic Regression" else "Rule Fallback",
                                if (isMl) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                if (isMl) AiPalette.Emerald else AiPalette.Amber
                            )
                        }
                        Text("Algorithm: ${resp.modelInfo.algorithm}", color = AiPalette.MutedText, fontSize = 12.sp)
                        Text("Training samples in DB: ${resp.modelInfo.trainingSamples}", color = AiPalette.MutedText, fontSize = 12.sp)
                        if (resp.modelInfo.trainedAccuracy != null) {
                            Text(
                                "Accuracy — Baseline: ${((resp.modelInfo.baselineAccuracy ?: 0.0) * 100).toInt()}% vs Trained: ${(resp.modelInfo.trainedAccuracy * 100).toInt()}%",
                                color = AiPalette.Emerald,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                        if (resp.modelInfo.reason.isNotBlank()) {
                            Text(resp.modelInfo.reason, color = AiPalette.MutedText, fontSize = 11.sp)
                        }
                    }
                }

                if (resp.matches.isEmpty()) {
                    item {
                        AiSectionCard {
                            Text("No registered riders found yet for these filters.", color = AiPalette.MutedText)
                        }
                    }
                } else {
                    items(resp.matches) { match ->
                        AiSectionCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(match.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AiPalette.DeepNavy)
                                        if (match.isVerified) {
                                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = AiPalette.OceanBlue, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text("${match.motorcycle} (${match.motorcycleCc}cc) • ${match.city}", color = AiPalette.MutedText, fontSize = 12.sp)
                                    Text("${match.experience} • Budget ₹${match.budget} • ${match.destination}", color = AiPalette.MutedText, fontSize = 12.sp)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    AiPillBadge(
                                        "${match.compatibilityPercentage}% Match",
                                        AiPalette.Emerald.copy(alpha = 0.14f),
                                        AiPalette.Emerald
                                    )
                                    match.behaviourScore?.let { bs ->
                                        Spacer(Modifier.height(4.dp))
                                        Text("Ride Score: $bs", fontSize = 11.sp, color = AiPalette.OceanBlue, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            match.reasons.forEach { reason ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiPalette.Emerald, modifier = Modifier.size(14.dp))
                                    Text(reason, fontSize = 12.sp, color = AiPalette.DeepNavy)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenRidersTab,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Connect in Riders Screen")
                            }
                        }
                    }
                }
            }

            if (state.isLoading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

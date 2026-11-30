package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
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
import com.example.routemate.data.remote.AutoRecommendedTeamDto
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun AutoTeamBuilderScreen(
    onBack: () -> Unit,
    onOpenTeamsTab: () -> Unit = {},
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var destination by remember { mutableStateOf("Ooty") }
    var startingCity by remember { mutableStateOf("Chennai") }
    var dates by remember { mutableStateOf("Upcoming Weekend") }
    var budgetStr by remember { mutableStateOf("5000") }
    var style by remember { mutableStateOf("Scenic") }
    var experience by remember { mutableStateOf("Intermediate") }
    var maxRidersStr by remember { mutableStateOf("5") }

    var pendingConfirmTeam by remember { mutableStateOf<AutoRecommendedTeamDto?>(null) }

    LaunchedEffect(Unit) {
        viewModel.buildAutoTeams(destination, startingCity, dates, 5000, style, experience, 5)
    }

    pendingConfirmTeam?.let { teamToCreate ->
        AlertDialog(
            onDismissRequest = { pendingConfirmTeam = null },
            title = { Text("Create Recommended Team?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Review before creation: This creates the team '${teamToCreate.teamName}' for ${teamToCreate.destination} (Budget ₹${teamToCreate.budget}, Capacity ${teamToCreate.maxCapacity}). No ride requests are sent automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmTeam = null
                        viewModel.confirmAndCreateTeam(teamToCreate) { }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Emerald)
                ) {
                    Text("Create Team", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmTeam = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Auto Team Builder",
                subtitle = "Cluster Compatible Riders Into Balanced Squads",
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
                    Text("Ride Preferences", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it },
                            label = { Text("Destination") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startingCity,
                            onValueChange = { startingCity = it },
                            label = { Text("Starting City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dates,
                            onValueChange = { dates = it },
                            label = { Text("Travel Dates") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = budgetStr,
                            onValueChange = { budgetStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Budget (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = style,
                            onValueChange = { style = it },
                            label = { Text("Style") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxRidersStr,
                            onValueChange = { maxRidersStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Riders") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.buildAutoTeams(
                                destination,
                                startingCity,
                                dates,
                                budgetStr.toIntOrNull() ?: 5000,
                                style,
                                experience,
                                maxRidersStr.toIntOrNull() ?: 5
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Find Balanced Team Suggestions", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading || state.isCreatingTeam) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.autoTeamData?.let { res ->
                if (res.recommendedTeams.isEmpty()) {
                    item {
                        AiSectionCard {
                            Text(res.message.ifBlank { "No open riders available without schedule conflicts." }, color = AiPalette.MutedText)
                        }
                    }
                } else {
                    items(res.recommendedTeams) { team ->
                        AiSectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(team.teamName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AiPalette.DeepNavy, modifier = Modifier.weight(1f))
                                AiPillBadge("${team.compatibilityPercentage}% Fit", AiPalette.Emerald.copy(alpha = 0.14f), AiPalette.Emerald)
                            }
                            Text(
                                "${team.startingCity} → ${team.destination} • ${team.travelDates} • Budget ₹${team.budget}",
                                color = AiPalette.MutedText,
                                fontSize = 12.sp
                            )
                            Text("Squad Size: ${team.totalRiders} / ${team.maxCapacity} riders (including you)", fontSize = 12.sp, color = AiPalette.OceanBlue, fontWeight = FontWeight.SemiBold)

                            team.reasons.forEach { r ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AiPalette.Emerald, modifier = Modifier.size(14.dp))
                                    Text(r, fontSize = 12.sp, color = AiPalette.DeepNavy)
                                }
                            }

                            HorizontalDivider()
                            Text("Suggested Registered Members (${team.members.size}):", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                            team.members.forEach { m ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("• ${m.fullName}", fontWeight = FontWeight.Medium, fontSize = 12.sp, color = AiPalette.DeepNavy)
                                    if (m.isVerified) {
                                        Icon(Icons.Default.Verified, contentDescription = "Verified", tint = AiPalette.OceanBlue, modifier = Modifier.size(13.dp))
                                    }
                                    Text("(${m.experience}, ${m.motorcycle}, ₹${m.budget})", fontSize = 11.sp, color = AiPalette.MutedText)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { pendingConfirmTeam = team },
                                    colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Emerald),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Review & Create Team", color = Color.White, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = onOpenTeamsTab,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Open Teams", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

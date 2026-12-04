package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun SmartRestStopsScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var tripIdStr by remember { mutableStateOf("") }
    var startingLocation by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Smart Rest Stops",
                subtitle = "Route Break Suggestions & Co-Rider Sync",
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
                    Text("Trip ID (Optional, for Co-Rider Sync)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AiPalette.DeepNavy)
                    OutlinedTextField(
                        value = tripIdStr,
                        onValueChange = { tripIdStr = it.filter { c -> c.isDigit() } },
                        placeholder = { Text("Enter active Team/Trip ID") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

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

                    Button(
                        onClick = { viewModel.loadSmartRestStops(tripIdStr.toIntOrNull(), startingLocation, destination) },
                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Emerald),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Find & Sync Rest Stops", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.smartRestStopsData?.let { res ->
                if (res.synchronizedStops.isNotEmpty()) {
                    item {
                        Text("Synchronized Trip Rest Stops", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 15.sp)
                    }
                    items(res.synchronizedStops) { s ->
                        AiSectionCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(s.placeName, fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, modifier = Modifier.weight(1f))
                                AiPillBadge(s.status.uppercase(), AiPalette.OceanBlue.copy(alpha = 0.14f), AiPalette.OceanBlue)
                            }
                            Text("${s.placeType} • Selected by ${s.selectedByName ?: "Member"}", fontSize = 12.sp, color = AiPalette.MutedText)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.respondRestStop(s.id, "confirmed", tripIdStr.toIntOrNull(), startingLocation, destination) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Confirm") }
                                OutlinedButton(
                                    onClick = { viewModel.respondRestStop(s.id, "declined", tripIdStr.toIntOrNull(), startingLocation, destination) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Decline") }
                            }
                        }
                    }
                }

                if (res.suggestions.isNotEmpty()) {
                    item {
                        Text("Suggested Stops Along Route", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy, fontSize = 15.sp)
                    }
                    items(res.suggestions) { stop ->
                        AiSectionCard {
                            Text(stop.placeName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AiPalette.DeepNavy)
                            Text("${stop.placeType} • ${stop.distanceFromRoute} • ETA ${stop.estimatedArrival}", fontSize = 12.sp, color = AiPalette.MutedText)
                            Text(stop.reason, fontSize = 12.sp, color = AiPalette.OceanBlue)
                            val tid = tripIdStr.toIntOrNull()
                            if (tid != null) {
                                Button(
                                    onClick = { viewModel.selectRestStop(tid, stop, startingLocation, destination) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AiPalette.OceanBlue),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Select & Sync with Trip", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

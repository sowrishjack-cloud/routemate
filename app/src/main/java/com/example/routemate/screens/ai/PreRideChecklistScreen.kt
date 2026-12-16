package com.example.routemate.screens.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
fun PreRideChecklistScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadPreRideChecklist()
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "AI Pre-Ride Checklist",
                subtitle = "Verified rider readiness & saved progress",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.resetPreRideChecklist() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Checklist", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        val data = state.preRideChecklistData
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AiFeedbackBanner(
                    errorMessage = state.errorMessage,
                    successMessage = state.actionSuccess,
                    onRetry = { viewModel.loadPreRideChecklist() },
                    onDismiss = { viewModel.clearFeedback() }
                )
            }

            if (state.isLoading && data == null) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AiPalette.OceanBlue)
                    }
                }
            }

            data?.let { checklist ->
                item {
                    AiSectionCard(title = "Ride Readiness", icon = Icons.Default.Checklist) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${checklist.completionPercentage}% Complete",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = if (checklist.completionPercentage == 100) AiPalette.Emerald else AiPalette.OceanBlue
                            )
                            AiPillBadge(
                                text = "${checklist.completedCount}/${checklist.totalCount} Checked",
                                bgColor = if (checklist.completionPercentage == 100) AiPalette.Emerald.copy(alpha = 0.16f) else AiPalette.OceanBlue.copy(alpha = 0.16f),
                                textColor = if (checklist.completionPercentage == 100) AiPalette.Emerald else AiPalette.OceanBlue
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (checklist.completionPercentage / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = if (checklist.completionPercentage == 100) AiPalette.Emerald else AiPalette.OceanBlue,
                            trackColor = AiPalette.CardBorder
                        )
                        Text(
                            text = checklist.readinessSummary,
                            fontSize = 12.sp,
                            color = if (checklist.incompleteImportantItems.isNotEmpty()) AiPalette.Amber else AiPalette.Emerald,
                            fontWeight = FontWeight.Medium
                        )
                        if (checklist.incompleteImportantItems.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AiPalette.Amber.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AiPalette.Amber, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Critical checks pending: ${checklist.incompleteImportantItems.joinToString(", ")}",
                                        fontSize = 12.sp,
                                        color = AiPalette.DeepNavy
                                    )
                                }
                            }
                        }
                    }
                }

                val categories = listOf(
                    "BIKE CHECK" to Icons.Default.Build,
                    "SAFETY CHECK" to Icons.Default.HealthAndSafety,
                    "DOCUMENT CHECK" to Icons.Default.Description,
                    "TRAVEL CHECK" to Icons.Default.Backpack
                )
                items(categories) { (category, catIcon) ->
                    val categoryItems = checklist.items.filter { it.category == category }
                    if (categoryItems.isNotEmpty()) {
                        val doneInCat = categoryItems.count { it.checked }
                        AiSectionCard(title = "$category ($doneInCat/${categoryItems.size})", icon = catIcon) {
                            categoryItems.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.togglePreRideChecklistItem(item.id) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.checked,
                                        onCheckedChange = { viewModel.togglePreRideChecklistItem(item.id) },
                                        colors = CheckboxDefaults.colors(checkedColor = AiPalette.OceanBlue)
                                    )
                                    Text(
                                        text = item.label,
                                        fontSize = 14.sp,
                                        color = AiPalette.DeepNavy,
                                        fontWeight = if (item.important) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (item.important && !item.checked) {
                                        AiPillBadge("Critical", AiPalette.Danger.copy(alpha = 0.14f), AiPalette.Danger)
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

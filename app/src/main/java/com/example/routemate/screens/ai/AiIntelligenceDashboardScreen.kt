package com.example.routemate.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.viewmodel.AiIntelligenceModule
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@Composable
fun AiIntelligenceDashboardScreen(
    onBack: () -> Unit,
    onOpenModule: (AiIntelligenceModule) -> Unit,
    onOpenStructuredTripPlanner: () -> Unit,
    onOpenSavedPlans: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val context = LocalContext.current
    val session = remember { SessionManager.getInstance(context) }
    val userId = remember { session.getUserId() }
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(userId) {
        viewModel.loadDashboardSummary(userId)
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "RouteMate AI Intelligence",
                subtitle = "Your smart riding companion for safer and smarter journeys.",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.loadDashboardSummary(userId) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh AI", tint = Color.White)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Hero Status Summary Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF101D40),
                    border = BorderStroke(1.dp, AiPalette.CyanAccent.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = AiPalette.CyanAccent)
                            Text(
                                "AI Intelligence Engine",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            val modeLabel = if (state.compatibilityData?.modelInfo?.modelMode == "logistic_regression") "ML Trained" else "Smart Fallback"
                            AiPillBadge(modeLabel, AiPalette.CyanAccent.copy(alpha = 0.2f), AiPalette.CyanAccent)
                        }

                        Text(
                            "Your smart riding companion for safer and smarter journeys.",
                            color = Color(0xFFCFDDF2),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricMiniTile(
                                label = "Trust Score",
                                value = state.trustProfile?.trustScore?.let { "$it/100" } ?: "--",
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniTile(
                                label = "Matches Ready",
                                value = "${state.compatibilityData?.matches?.size ?: 0}",
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniTile(
                                label = "AI Tools",
                                value = "${AiIntelligenceModule.entries.size}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AiPalette.OceanBlue)
                }
            }

            item {
                Text(
                    "Intelligence Modules",
                    color = AiPalette.DeepNavy,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(AiIntelligenceModule.entries) { module ->
                val icon = moduleIcon(module)
                val accent = moduleColor(module)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenModule(module) },
                    shape = RoundedCornerShape(16.dp),
                    color = AiPalette.CardBg,
                    border = BorderStroke(1.dp, AiPalette.CardBorder),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Left: circular feature icon
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        }

                        // Left-middle: feature title + description (bounded width via weight(1f))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = module.title,
                                color = AiPalette.DeepNavy,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = module.subtitle,
                                color = AiPalette.MutedText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Right: compact horizontal badge + navigation arrow, vertically centered
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiPillBadge(
                                text = module.badge,
                                bgColor = accent.copy(alpha = 0.14f),
                                textColor = accent
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open ${module.title}",
                                tint = AiPalette.MutedText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.08f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(label, color = Color(0xFFB3C7E6), fontSize = 11.sp)
        }
    }
}

private fun moduleIcon(m: AiIntelligenceModule): ImageVector = when (m) {
    AiIntelligenceModule.FUEL_CALCULATOR -> Icons.Default.LocalGasStation
    AiIntelligenceModule.PRE_RIDE_CHECKLIST -> Icons.Default.Checklist
    AiIntelligenceModule.WEATHER_ADVISOR -> Icons.Default.WbSunny
    AiIntelligenceModule.TRIP_COST_PREDICTOR -> Icons.Default.CurrencyRupee
    AiIntelligenceModule.RIDER_TRUST_COMPATIBILITY -> Icons.Default.Hub
    AiIntelligenceModule.BEST_SEASON_TO_TRAVEL -> Icons.Default.CalendarMonth
    AiIntelligenceModule.RIDING_GEAR_ADVISOR -> Icons.Default.Shield
}

private fun moduleColor(m: AiIntelligenceModule): Color = when (m) {
    AiIntelligenceModule.FUEL_CALCULATOR -> Color(0xFF0EA5E9)
    AiIntelligenceModule.PRE_RIDE_CHECKLIST -> Color(0xFF0D9488)
    AiIntelligenceModule.WEATHER_ADVISOR -> Color(0xFF0284C7)
    AiIntelligenceModule.TRIP_COST_PREDICTOR -> Color(0xFF168568)
    AiIntelligenceModule.RIDER_TRUST_COMPATIBILITY -> Color(0xFF1764C0)
    AiIntelligenceModule.BEST_SEASON_TO_TRAVEL -> Color(0xFFD97706)
    AiIntelligenceModule.RIDING_GEAR_ADVISOR -> Color(0xFFE65100)
}

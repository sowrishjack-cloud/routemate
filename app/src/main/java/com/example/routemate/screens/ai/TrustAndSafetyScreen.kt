package com.example.routemate.screens.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.viewmodel.AiIntelligenceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrustAndSafetyScreen(
    onBack: () -> Unit,
    viewModel: AiIntelligenceViewModel = viewModel()
) {
    val context = LocalContext.current
    val session = remember { SessionManager.getInstance(context) }
    val myUserId = remember { session.getUserId().coerceAtLeast(1) }
    val state by viewModel.uiState.collectAsState()
    var lookupIdStr by remember { mutableStateOf(myUserId.toString()) }

    LaunchedEffect(myUserId) {
        viewModel.loadTrustAndModeration(myUserId)
    }

    Scaffold(
        containerColor = AiPalette.PageBg,
        topBar = {
            AiModuleTopBar(
                title = "Trust Score & Moderation",
                subtitle = "Rider Credibility, Sentiment Tags & Spam Review Flags",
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
                    Text("Inspect Rider Trust Profile", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = lookupIdStr,
                            onValueChange = { lookupIdStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Rider User ID") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { viewModel.loadTrustAndModeration(lookupIdStr.toIntOrNull() ?: myUserId) },
                            colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Amber),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Analyze", color = Color.White)
                        }
                    }
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            state.trustProfile?.let { tp ->
                item {
                    AiSectionCard {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AiPalette.OceanBlue)
                                Text(
                                    tp.fullName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = AiPalette.DeepNavy,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            AiPillBadge(
                                "Trust ${tp.trustScore}/100",
                                if (tp.trustScore >= 75) AiPalette.Emerald.copy(alpha = 0.14f) else AiPalette.Amber.copy(alpha = 0.14f),
                                if (tp.trustScore >= 75) AiPalette.Emerald else AiPalette.Amber
                            )
                        }
                        Text(
                            "Verification: ${tp.verificationStatus} • Reviews: ${tp.reviewCount} • Reported: ${tp.reportedCount}",
                            fontSize = 12.sp,
                            color = AiPalette.MutedText
                        )
                        tp.faceSimilarityScore?.let { fs ->
                            Text("Selfie-to-ID Similarity Score: ${fs.toInt()}% (Advisory)", fontSize = 12.sp, color = AiPalette.OceanBlue)
                        }
                        if (tp.sentimentTags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tp.sentimentTags.forEach { tag ->
                                    AiPillBadge(tag, AiPalette.IceBg, AiPalette.OceanBlue)
                                }
                            }
                        }
                        HorizontalDivider()
                        tp.signals.forEach { s ->
                            Text("• $s", fontSize = 12.sp, color = AiPalette.DeepNavy)
                        }
                    }
                }
            }

            state.moderationData?.let { mod ->
                item {
                    Text(
                        "Suspicious / Duplicate Profiles (${mod.flaggedProfiles.size})",
                        fontWeight = FontWeight.Bold,
                        color = AiPalette.DeepNavy,
                        fontSize = 15.sp
                    )
                }
                if (mod.flaggedProfiles.isEmpty()) {
                    item { AiSectionCard { Text("No duplicate or suspicious profiles flagged.", color = AiPalette.MutedText) } }
                } else {
                    items(mod.flaggedProfiles) { fp ->
                        AiSectionCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${fp.fullName} (#${fp.userId})",
                                    fontWeight = FontWeight.Bold,
                                    color = AiPalette.DeepNavy,
                                    modifier = Modifier.weight(1f)
                                )
                                AiPillBadge("${fp.status} • Risk ${fp.riskScore}", AiPalette.Amber.copy(alpha = 0.14f), AiPalette.Amber)
                            }
                            Text(fp.flagReason, fontSize = 12.sp, color = AiPalette.MutedText)
                            Text("Flagged for review — never auto-banned.", fontSize = 11.sp, color = AiPalette.MutedText)
                            if (mod.isAdmin && fp.status == "pending") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.moderateProfile(fp.id, "dismiss", lookupIdStr.toIntOrNull() ?: myUserId) }) {
                                        Text("Dismiss")
                                    }
                                    Button(
                                        onClick = { viewModel.moderateProfile(fp.id, "approve", lookupIdStr.toIntOrNull() ?: myUserId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Danger)
                                    ) {
                                        Text("Confirm Flag", color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        "Flagged Spam / Abusive Reviews (${mod.flaggedReviews.size})",
                        fontWeight = FontWeight.Bold,
                        color = AiPalette.DeepNavy,
                        fontSize = 15.sp
                    )
                }
                if (mod.flaggedReviews.isEmpty()) {
                    item { AiSectionCard { Text("No spam or abusive reviews currently flagged.", color = AiPalette.MutedText) } }
                } else {
                    items(mod.flaggedReviews) { fr ->
                        AiSectionCard {
                            Text("${fr.reviewerName} → ${fr.reviewedName} (${fr.rating}★)", fontWeight = FontWeight.Bold, color = AiPalette.DeepNavy)
                            Text("\"${fr.reviewText}\"", fontSize = 12.sp, color = AiPalette.DeepNavy)
                            fr.spamReason?.let { Text("Flag reason: $it", fontSize = 11.sp, color = AiPalette.Danger) }
                            if (mod.isAdmin) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { viewModel.moderateReview(fr.id, "approve", lookupIdStr.toIntOrNull() ?: myUserId) }) {
                                        Text("Approve Safe")
                                    }
                                    Button(
                                        onClick = { viewModel.moderateReview(fr.id, "reject", lookupIdStr.toIntOrNull() ?: myUserId) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AiPalette.Danger)
                                    ) {
                                        Text("Confirm Reject", color = Color.White)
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

package com.example.routemate.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.components.RiderAvatar
import com.example.routemate.data.remote.*
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiderFeedbackScreen(
    onBack: () -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<List<EligiblePendingPartnerDto>>(emptyList()) }
    var submitted by remember { mutableStateOf<List<SubmittedFeedbackItemDto>>(emptyList()) }
    var selectedPartner by remember { mutableStateOf<EligiblePendingPartnerDto?>(null) }

    val loadData: () -> Unit = {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                val res = RetrofitClient.getApiService().getEligibleFeedbackPartners()
                if (res.isSuccess && res.data != null) {
                    pending = res.data.pendingFeedback
                    submitted = res.data.submittedFeedback
                } else {
                    errorMessage = res.message ?: "Unable to load rider feedback data."
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Failed to load rider feedback."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadData() }

    Scaffold(
        containerColor = if (isDark) DarkBackground else IceBlue,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (selectedPartner != null) "Give Feedback" else "Rider Feedback",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = if (selectedPartner != null) selectedPartner!!.fullName else "Rate your connected riding partners",
                            fontSize = 12.sp,
                            color = if (isDark) DarkTextSecondary else Color.Gray
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedPartner != null) selectedPartner = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isDark) DarkSurface else Color.White,
                    titleContentColor = if (isDark) DarkTextPrimary else DeepNavy,
                    navigationIconContentColor = if (isDark) Cyan else OceanBlue
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (selectedPartner != null) {
                RiderFeedbackFormView(
                    partner = selectedPartner!!,
                    isDark = isDark,
                    onCancel = { selectedPartner = null },
                    onSubmitted = { sentiment ->
                        val name = selectedPartner!!.fullName
                        selectedPartner = null
                        successMessage = "Feedback submitted for $name (Sentiment: ${sentiment.replaceFirstChar { it.uppercase() }})."
                        loadData()
                    }
                )
            } else if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = if (isDark) Cyan else OceanBlue
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (successMessage != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.14f)),
                                border = BorderStroke(1.dp, AccentGreen.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = successMessage!!,
                                    color = AccentGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(errorMessage!!, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                                    TextButton(onClick = loadData) { Text("Retry") }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Connected Partners (${pending.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )
                    }

                    if (pending.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = "No pending partner feedback right now. Connect with riders or complete a ride together to give feedback.",
                                    color = if (isDark) DarkTextSecondary else Color.Gray,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(pending, key = { idx, p -> "pending_${idx}_${p.userId}" }) { _, p ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        RiderAvatar(name = p.fullName, avatarUrl = p.avatarUrl, size = 46.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    p.fullName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = if (isDark) DarkTextPrimary else DeepNavy
                                                )
                                                Surface(
                                                    color = AccentGreen.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = p.connectionStatus.ifBlank { "CONNECTED" },
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AccentGreen,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (p.trustScore != null) {
                                                    "Trust: ${p.trustScore}/100 (${p.trustLabel})"
                                                } else {
                                                    "Trust: Not enough feedback yet"
                                                },
                                                fontSize = 12.sp,
                                                color = if (p.trustScore != null) (if (isDark) Cyan else OceanBlue) else (if (isDark) DarkTextSecondary else Color.Gray),
                                                fontWeight = FontWeight.Medium
                                            )
                                            if (p.destination.isNotBlank()) {
                                                Text(
                                                    text = "${if (p.feedbackType == "verified_trip_feedback") "Verified Completed Trip" else "Partner Feedback"} • ${p.destination}",
                                                    fontSize = 11.sp,
                                                    color = if (isDark) DarkTextSecondary else Color.Gray
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { selectedPartner = p },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isDark) Cyan else OceanBlue,
                                            contentColor = if (isDark) DeepNavy else Color.White
                                        )
                                    ) {
                                        Icon(Icons.Default.RateReview, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Give Feedback", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Submitted Feedback (${submitted.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )
                    }

                    if (submitted.isEmpty()) {
                        item {
                            Text(
                                text = "You have not submitted any partner feedback yet.",
                                fontSize = 12.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray
                            )
                        }
                    } else {
                        itemsIndexed(submitted, key = { idx, item -> "sub_${idx}_${item.reviewId}" }) { _, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        RiderAvatar(name = item.fullName, avatarUrl = item.avatarUrl, size = 38.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.fullName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (isDark) DarkTextPrimary else DeepNavy)
                                            Text(
                                                "${if (item.feedbackType == "verified_trip_feedback") "Verified Trip Feedback" else "Partner Feedback"} • ${item.rating}★",
                                                fontSize = 12.sp,
                                                color = if (isDark) DarkTextSecondary else Color.Gray
                                            )
                                        }
                                        Surface(
                                            color = AccentGreen.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(13.dp))
                                                Text("Submitted", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentGreen)
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Sentiment: ${item.sentiment.replaceFirstChar { it.uppercase() }}${if (item.topics.isNotEmpty()) " • Topics: ${item.topics.joinToString(", ")}" else ""}",
                                        fontSize = 11.sp,
                                        color = if (isDark) Cyan else OceanBlue,
                                        fontWeight = FontWeight.Medium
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

@Composable
private fun RiderFeedbackFormView(
    partner: EligiblePendingPartnerDto,
    isDark: Boolean,
    onCancel: () -> Unit,
    onSubmitted: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var overallRating by remember { mutableIntStateOf(0) }
    var punctualityRating by remember { mutableIntStateOf(0) }
    var safetyRating by remember { mutableIntStateOf(0) }
    var cooperationRating by remember { mutableIntStateOf(0) }
    var paceRating by remember { mutableIntStateOf(0) }
    var communicationRating by remember { mutableIntStateOf(0) }
    var reviewText by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
            border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RiderAvatar(name = partner.fullName, avatarUrl = partner.avatarUrl, size = 50.dp)
                    Column {
                        Text(partner.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (isDark) DarkTextPrimary else DeepNavy)
                        Text(
                            text = if (partner.feedbackType == "verified_trip_feedback") "Verified Completed Trip • ${partner.destination}" else "Connected Riding Partner",
                            fontSize = 12.sp,
                            color = if (isDark) Cyan else OceanBlue
                        )
                    }
                }

                StarRatingRow("Overall Rating *", overallRating, isDark) { overallRating = it; formError = null }
                StarRatingRow("Punctuality *", punctualityRating, isDark) { punctualityRating = it; formError = null }
                StarRatingRow("Road Safety *", safetyRating, isDark) { safetyRating = it; formError = null }
                StarRatingRow("Cooperation *", cooperationRating, isDark) { cooperationRating = it; formError = null }
                StarRatingRow("Riding Behaviour *", paceRating, isDark) { paceRating = it; formError = null }
                StarRatingRow("Communication *", communicationRating, isDark) { communicationRating = it; formError = null }

                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { reviewText = it; formError = null },
                    label = { Text("Written Feedback") },
                    placeholder = { Text("Write your experience about this riding partner...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (formError != null) {
                    Text(formError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = !submitting,
                        onClick = {
                            if (overallRating !in 1..5 || punctualityRating !in 1..5 || safetyRating !in 1..5 ||
                                cooperationRating !in 1..5 || paceRating !in 1..5 || communicationRating !in 1..5
                            ) {
                                formError = "Please select ratings (1–5) for overall and all 5 categories."
                                return@Button
                            }
                            submitting = true
                            formError = null
                            scope.launch {
                                try {
                                    val res = RetrofitClient.getApiService().submitPartnerFeedback(
                                        CreateFeedbackRequest(
                                            reviewedUserId = partner.userId,
                                            teamId = partner.teamId,
                                            rating = overallRating.toFloat(),
                                            punctualityRating = punctualityRating,
                                            safetyRating = safetyRating,
                                            cooperationRating = cooperationRating,
                                            paceRating = paceRating,
                                            communicationRating = communicationRating,
                                            reviewText = reviewText.trim()
                                        )
                                    )
                                    if (res.isSuccess) {
                                        onSubmitted(res.data?.sentiment ?: "neutral")
                                    } else {
                                        formError = res.message ?: "Failed to submit feedback."
                                    }
                                } catch (e: Exception) {
                                    formError = e.localizedMessage ?: "Network error submitting feedback."
                                } finally {
                                    submitting = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        )
                    ) {
                        Text(if (submitting) "Submitting..." else "Submit Feedback", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StarRatingRow(
    label: String,
    value: Int,
    isDark: Boolean,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isDark) DarkTextPrimary else DeepNavy)
            if (value in 1..5) {
                Text("$value/5", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDark) Cyan else OceanBlue)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (s in 1..5) {
                Icon(
                    imageVector = if (s <= value) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "$label $s stars",
                    tint = if (s <= value) Color(0xFFF59E0B) else (if (isDark) DarkTextSecondary else Color.Gray),
                    modifier = Modifier.size(28.dp).clickable { onSelect(s) }
                )
            }
        }
    }
}

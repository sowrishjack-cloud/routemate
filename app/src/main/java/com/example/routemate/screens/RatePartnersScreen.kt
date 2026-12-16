package com.example.routemate.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.routemate.data.remote.CreateFeedbackRequest
import com.example.routemate.data.remote.FeedbackPartnerDto
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RatePartnersScreen(
    teamId: Int,
    onBack: () -> Unit
) {
    val isDark = AppSettingsState.isDarkMode
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var teamTitle by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var partners by remember { mutableStateOf<List<FeedbackPartnerDto>>(emptyList()) }

    LaunchedEffect(teamId) {
        isLoading = true
        errorMessage = null
        try {
            val res = RetrofitClient.getApiService().getTeamFeedbackTargets(teamId)
            if (res.isSuccess && res.data != null) {
                teamTitle = res.data.teamName
                destination = res.data.destination
                partners = res.data.partners
            } else {
                errorMessage = res.message ?: "Unable to load riding partners for feedback."
            }
        } catch (e: Exception) {
            errorMessage = e.localizedMessage ?: "Failed to load feedback partners."
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        containerColor = if (isDark) DarkBackground else IceBlue,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Rate Your Riding Partners", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (teamTitle.isNotBlank()) {
                            Text("$teamTitle • $destination", fontSize = 12.sp, color = if (isDark) DarkTextSecondary else Color.Gray)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = if (isDark) Cyan else OceanBlue
                    )
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(errorMessage!!, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                        OutlinedButton(onClick = onBack) { Text("Go Back") }
                    }
                }
                partners.isEmpty() -> {
                    Text(
                        "No other team members found for this completed trip.",
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(partners, key = { it.userId }) { partner ->
                            PartnerFeedbackCard(
                                partner = partner,
                                teamId = teamId,
                                isDark = isDark,
                                onSubmitted = { userId ->
                                    partners = partners.map {
                                        if (it.userId == userId) it.copy(alreadyRated = true) else it
                                    }
                                },
                                scope = scope
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerFeedbackCard(
    partner: FeedbackPartnerDto,
    teamId: Int,
    isDark: Boolean,
    onSubmitted: (Int) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    var rating by remember(partner.userId) { mutableIntStateOf(0) }
    var punctual by remember(partner.userId) { mutableStateOf<Boolean?>(null) }
    var followedSafety by remember(partner.userId) { mutableStateOf<Boolean?>(null) }
    var cooperative by remember(partner.userId) { mutableStateOf<Boolean?>(null) }
    var comfortablePace by remember(partner.userId) { mutableStateOf<Boolean?>(null) }
    var responsible by remember(partner.userId) { mutableStateOf<Boolean?>(null) }
    var reviewText by remember(partner.userId) { mutableStateOf("") }
    var submitting by remember(partner.userId) { mutableStateOf(false) }
    var localError by remember(partner.userId) { mutableStateOf<String?>(null) }
    var submittedSentiment by remember(partner.userId) { mutableStateOf<String?>(null) }

    val ratingLabels = mapOf(
        1 to "1 – Very Poor",
        2 to "2 – Poor",
        3 to "3 – Average",
        4 to "4 – Good",
        5 to "5 – Excellent"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
        border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RiderAvatar(name = partner.fullName, avatarUrl = partner.avatarUrl, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(partner.fullName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (isDark) DarkTextPrimary else DeepNavy)
                    Text(
                        "${partner.teamRole} • ${partner.motorcycle}${if (partner.motorcycleCc > 0) " (${partner.motorcycleCc}cc)" else ""}",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
                if (partner.alreadyRated) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Rated", tint = AccentGreen)
                }
            }

            if (partner.alreadyRated) {
                Text(
                    text = submittedSentiment?.let { "Feedback submitted (Sentiment: ${it.replaceFirstChar { c -> c.uppercase() }})" }
                        ?: "Feedback already submitted for this trip.",
                    fontSize = 12.sp,
                    color = AccentGreen,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text("Star Rating *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (isDark) DarkTextPrimary else DeepNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (star in 1..5) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "$star stars",
                            tint = if (star <= rating) Color(0xFFF59E0B) else (if (isDark) DarkTextSecondary else Color.Gray),
                            modifier = Modifier.size(32.dp).clickable { rating = star; localError = null }
                        )
                    }
                    if (rating in 1..5) {
                        Spacer(Modifier.width(6.dp))
                        Text(ratingLabels[rating] ?: "", fontSize = 12.sp, color = if (isDark) Cyan else OceanBlue, fontWeight = FontWeight.Medium)
                    }
                }

                YesNoQuestion("1. Was the rider punctual?", punctual, isDark) { punctual = it }
                YesNoQuestion("2. Did the rider follow road safety rules?", followedSafety, isDark) { followedSafety = it }
                YesNoQuestion("3. Was the rider cooperative with other team members?", cooperative, isDark) { cooperative = it }
                YesNoQuestion("4. Did the rider maintain a comfortable riding pace?", comfortablePace, isDark) { comfortablePace = it }
                YesNoQuestion("5. Was the rider responsible during the journey?", responsible, isDark) { responsible = it }

                OutlinedTextField(
                    value = reviewText,
                    onValueChange = { reviewText = it },
                    placeholder = { Text("Share your experience riding with this person...", fontSize = 13.sp) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (localError != null) {
                    Text(localError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                Button(
                    enabled = !submitting,
                    onClick = {
                        if (rating !in 1..5) {
                            localError = "Please select a star rating (1 to 5)."
                            return@Button
                        }
                        submitting = true
                        localError = null
                        scope.launch {
                            try {
                                val res = RetrofitClient.getApiService().submitPartnerFeedback(
                                    CreateFeedbackRequest(
                                        reviewedUserId = partner.userId,
                                        teamId = teamId,
                                        rating = rating.toFloat(),
                                        punctual = punctual,
                                        followedSafety = followedSafety,
                                        cooperative = cooperative,
                                        comfortablePace = comfortablePace,
                                        responsible = responsible,
                                        reviewText = reviewText.trim()
                                    )
                                )
                                if (res.isSuccess) {
                                    submittedSentiment = res.data?.sentiment
                                    onSubmitted(partner.userId)
                                } else {
                                    localError = res.message ?: "Failed to submit feedback."
                                }
                            } catch (e: Exception) {
                                localError = e.localizedMessage ?: "Network error submitting feedback."
                            } finally {
                                submitting = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun YesNoQuestion(
    question: String,
    value: Boolean?,
    isDark: Boolean,
    onSelect: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = question,
            fontSize = 12.sp,
            color = if (isDark) DarkTextSecondary else Color.DarkGray,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = value == true,
                onClick = { onSelect(true) },
                label = { Text("Yes", fontSize = 11.sp) }
            )
            FilterChip(
                selected = value == false,
                onClick = { onSelect(false) },
                label = { Text("No", fontSize = 11.sp) }
            )
        }
    }
}

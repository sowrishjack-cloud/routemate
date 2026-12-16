package com.example.routemate.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.routemate.utils.DestinationImageMapper
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.models.AppSettingsState
import com.example.routemate.models.Team
import com.example.routemate.ui.theme.*

@Composable
fun TeamCard(
    team: Team,
    onViewDetails: (Team) -> Unit,
    onJoinTeam: ((Team) -> Unit)? = null,
    onOpenChat: ((Team) -> Unit)? = null,
    onOpenBudget: ((Team) -> Unit)? = null,
    isJoinLoading: Boolean = false,
    isRequested: Boolean = false,
    isMember: Boolean = false,
    isOwnTeam: Boolean = false
) {
    val isDark = AppSettingsState.isDarkMode
    val context = LocalContext.current

    val imageRes = remember(team.destination, team.route) {
        DestinationImageMapper.getDestinationImageRes(team.destination, team.route)
    }
    val fallbackGradient = remember(team.destination, team.route) {
        DestinationImageMapper.getDestinationFallbackGradient(team.destination, team.route)
    }
    val imageModel = remember(team.imageUrl, imageRes) {
        team.imageUrl?.takeIf { it.isNotBlank() } ?: imageRes
    }
    val imageRequest = remember(context, imageModel, imageRes) {
        ImageRequest.Builder(context)
            .data(imageModel)
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .placeholder(imageRes)
            .error(imageRes)
            .fallback(imageRes)
            .build()
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) DarkSurface else Color.White
        ),
        border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(fallbackGradient)
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = team.destination.ifBlank { team.name },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xFF101D40).copy(alpha = 0.88f))
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = team.name ?: "Riding Crew",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (team.leaderIsVerified) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Leader",
                                tint = Cyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    val cleanRoute = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(
                        team.startingPoint,
                        team.destination,
                        team.route
                    )
                    Text(
                        "${team.dates ?: "Upcoming"} • $cleanRoute",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (team.leaderName.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RiderAvatar(
                            name = team.leaderName,
                            avatarUrl = team.leaderAvatar,
                            size = 36.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = team.leaderName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) DarkTextPrimary else DeepNavy
                                )
                                Surface(
                                    color = if (isDark) Cyan.copy(alpha = 0.18f) else OceanBlue.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "HOST",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDark) Cyan else OceanBlue,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (team.leaderIsVerified) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = "Verified Host",
                                        tint = if (isDark) Cyan else OceanBlue,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Joined Team Members (excluding Host)
                var selectedMemberName by remember(team.id) { mutableStateOf<String?>(null) }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Team Members (${team.members}/${team.target})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                    if (team.joinedMembers.isEmpty()) {
                        Text(
                            text = "No other riders joined yet",
                            fontSize = 11.sp,
                            color = if (isDark) DarkTextSecondary.copy(alpha = 0.7f) else Color.Gray
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            team.joinedMembers.forEach { member ->
                                Box(
                                    modifier = Modifier.clickable {
                                        selectedMemberName = if (selectedMemberName == member.fullName) null else member.fullName
                                    }
                                ) {
                                    RiderAvatar(
                                        name = member.fullName,
                                        avatarUrl = member.avatarUrl,
                                        size = 28.dp
                                    )
                                }
                            }
                        }
                        if (selectedMemberName != null) {
                            Text(
                                text = "Joined Member: $selectedMemberName",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) Cyan else OceanBlue
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${team.members} / ${team.target} Riders • ${team.availableSeats} spots left",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = AccentGreen
                    )

                    if (team.budget > 0) {
                        val formattedBudget = java.text.NumberFormat.getNumberInstance(java.util.Locale("en", "IN")).format(team.budget)
                        Text(
                            "₹$formattedBudget",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = if (isDark) Cyan else OceanBlue
                        )
                    } else {
                        Text(
                            "Budget not specified",
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (isDark) DarkTextSecondary else Color.Gray
                        )
                    }
                }

                Text(
                    team.description ?: "",
                    fontSize = 12.sp,
                    color = if (isDark) DarkTextSecondary else Color.Gray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onViewDetails(team) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        border = BorderStroke(1.dp, if (isDark) Cyan else Color(0xFF087BCE)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "View Team",
                            color = if (isDark) Cyan else Color(0xFF087BCE),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = {
                            onJoinTeam?.invoke(team)
                        },
                        enabled = !isJoinLoading && !isOwnTeam && !isMember && !isRequested && team.members < team.target,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isMember -> AccentGreen
                                isRequested -> AccentGreen
                                isOwnTeam -> Color(0xFF475569)
                                else -> if (isDark) Cyan else Color(0xFF079BB5)
                            },
                            contentColor = if (isMember || isRequested || isOwnTeam) Color.White else (if (isDark) DeepNavy else Color.White)
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isJoinLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isMember || isRequested -> Icons.Default.Check
                                    isOwnTeam -> Icons.Default.Verified
                                    else -> Icons.Default.GroupAdd
                                },
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                when {
                                    isOwnTeam -> "Your Team"
                                    isMember -> "Joined"
                                    team.members >= team.target -> "Full"
                                    isRequested -> "Requested"
                                    else -> "Join Team"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    if (onOpenChat != null) {
                        IconButton(
                            onClick = { onOpenChat(team) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDark) DarkBackground else Color(0xFFEAF3FF))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = "Team Chat",
                                tint = if (isDark) Cyan else Color(0xFF087BCE),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (onOpenBudget != null) {
                        IconButton(
                            onClick = { onOpenBudget(team) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDark) DarkBackground else Color(0xFFEAF3FF))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "Budget Splitter",
                                tint = if (isDark) Cyan else Color(0xFF079BB5),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

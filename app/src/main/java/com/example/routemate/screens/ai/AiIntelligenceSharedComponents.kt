package com.example.routemate.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*

object AiPalette {
    val DeepNavy: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkTextPrimary else Color(0xFF101D40)
    val HeaderBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurface else Color(0xFF101D40)
    val PageBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkBackground else Color(0xFFF6F9FC)
    val CardBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurface else Color.White
    val CardBorder: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkBorder else Color(0xFFE3ECF7)
    val OceanBlue: Color @Composable get() = if (AppSettingsState.isDarkMode) Color(0xFF42D9F5) else Color(0xFF1764C0)
    val CyanAccent = Color(0xFF42D9F5)
    val IceBg: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkSurfaceVariant else Color(0xFFEDF5FF)
    val Emerald = Color(0xFF168568)
    val Amber = Color(0xFFD97706)
    val Danger = Color(0xFFDC2626)
    val MutedText: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkTextSecondary else Color(0xFF5A6B87)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModuleTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFB3C7E6),
                    fontSize = 12.sp
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (AppSettingsState.isDarkMode) DarkSurface else Color(0xFF101D40)
        )
    )
}

@Composable
fun AiSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AiPalette.CardBg,
        border = BorderStroke(1.dp, AiPalette.CardBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun AiPillBadge(
    text: String,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        modifier = modifier.wrapContentWidth()
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AiFeedbackBanner(
    errorMessage: String?,
    successMessage: String? = null,
    onDismiss: () -> Unit = {}
) {
    if (!errorMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = AiPalette.Danger.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, AiPalette.Danger.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = AiPalette.Danger)
                Spacer(Modifier.width(8.dp))
                Text(errorMessage, color = AiPalette.Danger, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Dismiss", fontSize = 12.sp) }
            }
        }
    } else if (!successMessage.isNullOrBlank()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = AiPalette.Emerald.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, AiPalette.Emerald.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(successMessage, color = AiPalette.Emerald, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("OK", fontSize = 12.sp) }
            }
        }
    }
}

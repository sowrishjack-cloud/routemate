package com.example.routemate.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.ui.theme.Cyan
import com.example.routemate.ui.theme.OceanBlue

/**
 * Displays a rider's real uploaded profile photo from the backend when available,
 * or a neutral initials/person placeholder (never a hardcoded ic_avatar_1 image).
 */
@Composable
fun RiderAvatar(
    name: String?,
    avatarUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    borderColor: Color? = null
) {
    val context = LocalContext.current
    val resolvedUrl = remember(avatarUrl) {
        val raw = avatarUrl?.trim()
        if (raw.isNullOrBlank() || raw.startsWith("ic_avatar_")) {
            null
        } else {
            RetrofitClient.resolveMediaUrl(raw)
        }
    }
    var loadFailed by remember(resolvedUrl) { mutableStateOf(false) }

    val initials = remember(name) {
        name.orEmpty()
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
    }

    val boxMod = modifier
        .size(size)
        .clip(CircleShape)
        .then(if (borderColor != null) Modifier.border(1.5.dp, borderColor, CircleShape) else Modifier)
        .background(
            Brush.linearGradient(
                colors = listOf(OceanBlue, Cyan)
            )
        )

    Box(
        modifier = boxMod,
        contentAlignment = Alignment.Center
    ) {
        if (!resolvedUrl.isNullOrBlank() && !loadFailed) {
            val request = remember(context, resolvedUrl) {
                ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = name ?: "Rider avatar",
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (initials.isNotEmpty()) {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = name ?: "Rider",
                tint = Color.White,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

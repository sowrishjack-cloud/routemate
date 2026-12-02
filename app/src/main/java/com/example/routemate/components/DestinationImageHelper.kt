package com.example.routemate.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Brush
import com.example.routemate.utils.DestinationImageMapper

/**
 * Compatibility facade delegating all destination image resolution to [DestinationImageMapper].
 */
object DestinationImageHelper {

    @DrawableRes
    fun getDestinationImageRes(destination: String?): Int {
        return DestinationImageMapper.getDestinationImageRes(destination)
    }

    fun getDestinationFallbackGradient(destination: String?, isDark: Boolean): Brush {
        return DestinationImageMapper.getDestinationFallbackGradient(destination)
    }

    fun getDestinationTagline(destination: String?): String {
        return DestinationImageMapper.getDestinationTagline(destination)
    }
}

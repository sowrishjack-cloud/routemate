package com.example.routemate.utils

import android.content.Context
import android.graphics.*
import android.util.LruCache
import org.maplibre.android.annotations.Icon
import org.maplibre.android.annotations.IconFactory

enum class RiderMarkerType {
    CURRENT_USER,
    PARTNER_ORANGE,
    PARTNER_GREEN,
    PARTNER_PURPLE,
    PARTNER_CYAN,
    PARTNER_PINK,
    PARTNER_AMBER
}

object MotorcycleMarkerHelper {

    private val iconCache = LruCache<String, Icon>(64)
    private val bitmapCache = LruCache<String, Bitmap>(64)

    fun normalizeBearing5(bearing: Float): Int {
        val norm = ((bearing % 360f) + 360f) % 360f
        return ((norm / 5f).toInt() * 5) % 360
    }

    /**
     * Renders a circular rider profile-picture marker with a contrasting border and live/stale dot,
     * falling back cleanly to consistent colored initials when no uploaded photo is available.
     */
    fun getProfileAvatarMarkerBitmap(
        name: String,
        avatarBitmap: Bitmap?,
        isOnline: Boolean,
        ringColorHex: String
    ): Bitmap {
        val photoHash = avatarBitmap?.let { "${it.width}x${it.height}_${System.identityHashCode(it)}" } ?: "none"
        val cacheKey = "av_${name}_${photoHash}_${isOnline}_$ringColorHex"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val size = 116
        val cx = size / 2f
        val cy = size / 2f
        val radius = 44f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val ringColor = try {
            Color.parseColor(ringColorHex)
        } catch (_: Throwable) {
            Color.parseColor("#2563EB")
        }

        // Subtle drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
            maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawCircle(cx, cy + 3f, radius + 4f, shadowPaint)

        // Outer white + colored ring
        canvas.drawCircle(cx, cy, radius + 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(cx, cy, radius + 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ringColor })

        if (avatarBitmap != null && !avatarBitmap.isRecycled) {
            val scaled = Bitmap.createScaledBitmap(avatarBitmap, (radius * 2).toInt(), (radius * 2).toInt(), true)
            val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = Matrix()
            matrix.setTranslate(cx - radius, cy - radius)
            shader.setLocalMatrix(matrix)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawCircle(cx, cy, radius - 1f, imgPaint)
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - radius, cy - radius, cx + radius, cy + radius,
                    ringColor, Color.parseColor("#0F172A"), Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, radius - 1f, bgPaint)

            val initials = name.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .joinToString("")
                .ifEmpty { "R" }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 32f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val fm = textPaint.fontMetrics
            val textY = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(initials, cx, textY, textPaint)
        }

        // Live GPS status dot (bottom-right)
        val dotX = cx + radius * 0.72f
        val dotY = cy + radius * 0.72f
        canvas.drawCircle(dotX, dotY, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B1120") })
        canvas.drawCircle(
            dotX,
            dotY,
            8f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isOnline) Color.parseColor("#10B981") else Color.parseColor("#94A3B8")
            }
        )

        bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun getMotorcycleBitmap(
        name: String,
        speedKmh: Float,
        bearing: Float,
        isOnline: Boolean,
        type: RiderMarkerType = RiderMarkerType.CURRENT_USER
    ): Bitmap {
        val roundedBearing = normalizeBearing5(bearing).toFloat()
        val speedInt = speedKmh.toInt().coerceAtLeast(0)
        val cleanName = if (name.length > 10) name.take(9) + "…" else name
        val cacheKey = "bmp_${cleanName}_${speedInt}_${roundedBearing}_${isOnline}_$type"

        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }

        val bitmap = render3DMotorcycleMarker(
            name = cleanName,
            speedKmh = speedInt.toFloat(),
            bearing = roundedBearing,
            isOnline = isOnline,
            type = type
        )
        bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun getStartMarkerBitmap(title: String): Bitmap {
        val cacheKey = "bmp_start_$title"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val bmp = renderLocationPin(
            pinColor = Color.parseColor("#10B981"),
            label = "START",
            subLabel = title
        )
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    fun getDestinationMarkerBitmap(title: String): Bitmap {
        val cacheKey = "bmp_dest_$title"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val bmp = renderLocationPin(
            pinColor = Color.parseColor("#EF4444"),
            label = "DEST",
            subLabel = title
        )
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    fun getCompactMeetingPointBitmap(isConfirmed: Boolean): Bitmap {
        val cacheKey = "bmp_compact_mp_$isConfirmed"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val size = 84
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = size / 2f
        val fill = if (isConfirmed) Color.parseColor("#10B981") else Color.parseColor("#F59E0B")

        canvas.drawCircle(cx, 32f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(cx, 32f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })

        val pointer = Path().apply {
            moveTo(cx - 10f, 46f)
            lineTo(cx + 10f, 46f)
            lineTo(cx, 72f)
            close()
        }
        canvas.drawPath(pointer, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("M", cx, 38f, textPaint)

        bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun getMotorcycleIcon(
        context: Context,
        name: String,
        speedKmh: Float,
        bearing: Float,
        isOnline: Boolean,
        type: RiderMarkerType = RiderMarkerType.CURRENT_USER
    ): Icon {
        val roundedBearing = normalizeBearing5(bearing).toFloat()
        val speedInt = speedKmh.toInt().coerceAtLeast(0)
        val cleanName = if (name.length > 10) name.take(9) + "…" else name
        val cacheKey = "${cleanName}_${speedInt}_${roundedBearing}_${isOnline}_$type"

        iconCache.get(cacheKey)?.let { return it }

        val bitmap = getMotorcycleBitmap(
            name = cleanName,
            speedKmh = speedInt.toFloat(),
            bearing = roundedBearing,
            isOnline = isOnline,
            type = type
        )

        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getStartMarkerIcon(context: Context, title: String): Icon {
        val cacheKey = "start_marker_$title"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = getStartMarkerBitmap(title)
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getDestinationMarkerIcon(context: Context, title: String): Icon {
        val cacheKey = "dest_marker_$title"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = getDestinationMarkerBitmap(title)
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getWaypointMarkerIcon(context: Context, title: String): Icon {
        val cacheKey = "waypoint_marker_$title"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = renderLocationPin(
            pinColor = Color.parseColor("#F59E0B"),
            label = "STOP",
            subLabel = title
        )
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getMeetingPointMarkerIcon(context: Context, title: String): Icon {
        val cacheKey = "meeting_marker_$title"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = renderLocationPin(
            pinColor = Color.parseColor("#8B5CF6"),
            label = "MEET",
            subLabel = title
        )
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getMeetingPointStatusIcon(
        context: Context,
        label: String,
        isConfirmed: Boolean
    ): Icon {
        val cleanLabel = if (label.length > 22) label.take(21) + "…" else label
        val cacheKey = "mp_status_${cleanLabel}_$isConfirmed"
        iconCache.get(cacheKey)?.let { return it }

        val width = 260
        val height = 104
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val centerX = width / 2f

        val accentColor = if (isConfirmed) Color.parseColor("#10B981") else Color.parseColor("#F59E0B")
        val statusText = if (isConfirmed) "CONFIRMED" else "PENDING"

        val cardRect = RectF(6f, 6f, width - 6f, 78f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F20F172A") }
        canvas.drawRoundRect(cardRect, 14f, 14f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 14f, 14f, borderPaint)

        val pointerPath = Path().apply {
            moveTo(centerX - 9f, 78f)
            lineTo(centerX + 9f, 78f)
            lineTo(centerX, 98f)
            close()
        }
        canvas.drawPath(pointerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        val badgeRect = RectF(14f, 12f, width - 14f, 34f)
        canvas.drawRoundRect(badgeRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("📍 MEETING POINT • $statusText", badgeRect.centerX(), badgeRect.centerY() + 4f, badgePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(cleanLabel, centerX, 60f, labelPaint)

        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    fun getJoiningPointMarkerIcon(
        context: Context,
        placeName: String,
        userDistKm: Double,
        userEtaMins: Double,
        partnerName: String,
        partnerDistKm: Double,
        partnerEtaMins: Double,
        riderCount: Int,
        status: JoiningStatus
    ): Icon {
        val cacheKey = "join_marker_${placeName}_${userDistKm.toInt()}_${partnerDistKm.toInt()}_$status"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = renderDynamicJoiningPin(
            placeName = placeName,
            userDistKm = userDistKm,
            userEtaMins = userEtaMins,
            partnerName = partnerName,
            partnerDistKm = partnerDistKm,
            partnerEtaMins = partnerEtaMins,
            riderCount = riderCount,
            status = status
        )
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    private fun renderDynamicJoiningPin(
        placeName: String,
        userDistKm: Double,
        userEtaMins: Double,
        partnerName: String,
        partnerDistKm: Double,
        partnerEtaMins: Double,
        riderCount: Int,
        status: JoiningStatus
    ): Bitmap {
        val width = 280
        val height = 120
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = width / 2f
        val cleanPlace = if (placeName.length > 24) placeName.take(23) + "…" else placeName
        val cleanPartner = if (partnerName.length > 8) partnerName.take(7) + "…" else partnerName

        val (accentColor, statusText) = when (status) {
            JoiningStatus.ALL_JOINED_RIDING_TOGETHER -> Color.parseColor("#10B981") to "RIDING TOGETHER"
            JoiningStatus.RIDER_ARRIVED -> Color.parseColor("#F59E0B") to "RIDER ARRIVED"
            else -> Color.parseColor("#8B5CF6") to "$riderCount RIDERS"
        }

        // Card Rectangle
        val cardRect = RectF(6f, 6f, width - 6f, 92f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F00A1128") }
        canvas.drawRoundRect(cardRect, 14f, 14f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(cardRect, 14f, 14f, borderPaint)

        // Downward Pointer
        val pointerPath = Path().apply {
            moveTo(centerX - 8f, 92f)
            lineTo(centerX + 8f, 92f)
            lineTo(centerX, 108f)
            close()
        }
        val pointerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawPath(pointerPath, pointerPaint)

        // Header Tag: "JOIN RIDERS HERE"
        val headerRect = RectF(14f, 12f, width - 14f, 32f)
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawRoundRect(headerRect, 6f, 6f, headerBgPaint)

        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("⭐ JOIN RIDERS HERE • $statusText", headerRect.centerX(), headerRect.centerY() + 3.5f, headerTextPaint)

        // Landmark Name
        val placePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(cleanPlace, 14f, 52f, placePaint)

        // Two-Column Arrival & ETA Breakdown
        val userText = "You: ${String.format("%.1f", userDistKm)}km (${userEtaMins.toInt()}m)"
        val partnerText = "$cleanPartner: ${String.format("%.1f", partnerDistKm)}km (${partnerEtaMins.toInt()}m)"

        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(userText, 14f, 74f, detailPaint)

        val partnerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF9100")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(partnerText, width - 14f, 74f, partnerTextPaint)

        return bitmap
    }

    private fun render3DMotorcycleMarker(
        name: String,
        speedKmh: Float,
        bearing: Float,
        isOnline: Boolean,
        type: RiderMarkerType
    ): Bitmap {
        val width = 160
        val height = 180
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = width / 2f
        val centerY = 115f

        val (primaryColor, accentColor) = if (!isOnline) {
            Color.parseColor("#64748B") to Color.parseColor("#94A3B8")
        } else when (type) {
            RiderMarkerType.CURRENT_USER -> Color.parseColor("#00E5FF") to Color.parseColor("#0091EA")
            RiderMarkerType.PARTNER_ORANGE -> Color.parseColor("#FF6D00") to Color.parseColor("#FFAB00")
            RiderMarkerType.PARTNER_GREEN -> Color.parseColor("#00E676") to Color.parseColor("#00B0FF")
            RiderMarkerType.PARTNER_PURPLE -> Color.parseColor("#C51162") to Color.parseColor("#7C4DFF")
            RiderMarkerType.PARTNER_CYAN -> Color.parseColor("#0891B2") to Color.parseColor("#22D3EE")
            RiderMarkerType.PARTNER_PINK -> Color.parseColor("#DB2777") to Color.parseColor("#F472B6")
            RiderMarkerType.PARTNER_AMBER -> Color.parseColor("#D97706") to Color.parseColor("#FBBF24")
        }

        // ==========================================
        // 1. ROTATED 3D MOTORCYCLE MODEL & RIDER
        // ==========================================
        canvas.save()
        canvas.rotate(bearing, centerX, centerY)

        // Ground Drop Shadow (Oval for 3D elevation)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60000000")
            maskFilter = BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawOval(RectF(centerX - 20f, centerY - 38f, centerX + 20f, centerY + 42f), shadowPaint)

        // Headlight Beam Cone (forward projection)
        val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                centerX, centerY - 35f,
                centerX, centerY - 78f,
                Color.argb(120, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        val beamPath = Path().apply {
            moveTo(centerX - 6f, centerY - 35f)
            lineTo(centerX - 24f, centerY - 75f)
            lineTo(centerX + 24f, centerY - 75f)
            lineTo(centerX + 6f, centerY - 35f)
            close()
        }
        canvas.drawPath(beamPath, beamPaint)

        // Front Tire
        val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1C1917") }
        canvas.drawRoundRect(RectF(centerX - 4.5f, centerY - 38f, centerX + 4.5f, centerY - 14f), 3f, 3f, tirePaint)

        // Rear Tire
        canvas.drawRoundRect(RectF(centerX - 5.5f, centerY + 14f, centerX + 5.5f, centerY + 38f), 3f, 3f, tirePaint)

        // Motorcycle Frame & Dual Exhaust
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155") }
        canvas.drawRoundRect(RectF(centerX - 8f, centerY - 16f, centerX + 8f, centerY + 18f), 4f, 4f, framePaint)

        val exhaustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1") }
        canvas.drawRoundRect(RectF(centerX + 6.5f, centerY - 4f, centerX + 9.5f, centerY + 26f), 2f, 2f, exhaustPaint)

        // Fuel Tank & Aerodynamic Fairings (Primary vehicle body with gradient)
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                centerX - 10f, centerY,
                centerX + 10f, centerY,
                primaryColor,
                accentColor,
                Shader.TileMode.CLAMP
            )
        }
        val bodyPath = Path().apply {
            moveTo(centerX, centerY - 28f)
            lineTo(centerX + 9f, centerY - 10f)
            lineTo(centerX + 7f, centerY + 12f)
            lineTo(centerX, centerY + 16f)
            lineTo(centerX - 7f, centerY + 12f)
            lineTo(centerX - 9f, centerY - 10f)
            close()
        }
        canvas.drawPath(bodyPath, bodyPaint)

        // Racing Stripes on Tank
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRect(RectF(centerX - 1f, centerY - 26f, centerX + 1f, centerY + 12f), stripePaint)

        // Handlebars & Mirrors
        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            strokeWidth = 3f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(centerX - 18f, centerY - 20f, centerX + 18f, centerY - 20f, handlePaint)

        // Mirrors
        val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
        canvas.drawCircle(centerX - 18f, centerY - 22f, 2.5f, mirrorPaint)
        canvas.drawCircle(centerX + 18f, centerY - 22f, 2.5f, mirrorPaint)

        // Rider Torso & Riding Jacket
        val riderJacketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        canvas.drawOval(RectF(centerX - 8f, centerY - 8f, centerX + 8f, centerY + 10f), riderJacketPaint)

        // Helmet with 3D Visor
        val helmetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
        canvas.drawCircle(centerX, centerY - 4f, 6.5f, helmetPaint)

        val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#09090B") }
        canvas.drawArc(RectF(centerX - 5.5f, centerY - 9.5f, centerX + 5.5f, centerY + 1.5f), 180f, 180f, true, visorPaint)

        canvas.restore()

        // ==========================================
        // 2. UPRIGHT FLOATING RIDER HUD BADGE
        // ==========================================
        val badgeWidth = 138f
        val badgeHeight = 36f
        val badgeLeft = (width - badgeWidth) / 2f
        val badgeTop = 8f
        val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeWidth, badgeTop + badgeHeight)

        // Badge Background with border
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F00A1128") }
        canvas.drawRoundRect(badgeRect, 10f, 10f, badgeBgPaint)

        val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(badgeRect, 10f, 10f, badgeBorderPaint)

        // Small downward anchor pointer
        val pointerPath = Path().apply {
            moveTo(centerX - 6f, badgeTop + badgeHeight)
            lineTo(centerX + 6f, badgeTop + badgeHeight)
            lineTo(centerX, badgeTop + badgeHeight + 6f)
            close()
        }
        val pointerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
        canvas.drawPath(pointerPath, pointerPaint)

        // Online / Offline Status Dot
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isOnline) Color.parseColor("#00E676") else Color.parseColor("#EF4444")
        }
        canvas.drawCircle(badgeLeft + 10f, badgeTop + (badgeHeight / 2f), 3.5f, statusPaint)

        // Rider Name Text
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(name, badgeLeft + 18f, badgeTop + (badgeHeight / 2f) + 4f, namePaint)

        // Speed Badge Pill on the Right
        val speedText = "${speedKmh.toInt()} km/h"
        val speedBgRect = RectF(badgeLeft + badgeWidth - 54f, badgeTop + 6f, badgeLeft + badgeWidth - 6f, badgeTop + badgeHeight - 6f)
        val speedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryColor }
        canvas.drawRoundRect(speedBgRect, 6f, 6f, speedBgPaint)

        val speedTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A1128")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(speedText, speedBgRect.centerX(), speedBgRect.centerY() + 3.5f, speedTextPaint)

        return bitmap
    }

    private fun renderLocationPin(
        pinColor: Int,
        label: String,
        subLabel: String
    ): Bitmap {
        val width = 140
        val height = 75
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val centerX = width / 2f
        val cleanSubLabel = if (subLabel.length > 12) subLabel.take(11) + "…" else subLabel

        // Floating Card
        val cardRect = RectF(6f, 4f, width - 6f, 48f)
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F50F172A") }
        canvas.drawRoundRect(cardRect, 10f, 10f, cardBgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pinColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(cardRect, 10f, 10f, borderPaint)

        // Pin Pointer Triangle
        val pointerPath = Path().apply {
            moveTo(centerX - 7f, 48f)
            lineTo(centerX + 7f, 48f)
            lineTo(centerX, 62f)
            close()
        }
        val pointerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pinColor }
        canvas.drawPath(pointerPath, pointerPaint)

        // Label Pill (e.g. START / DEST)
        val pillRect = RectF(12f, 10f, 48f, 26f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pinColor }
        canvas.drawRoundRect(pillRect, 4f, 4f, pillPaint)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label, pillRect.centerX(), pillRect.centerY() + 3f, pillTextPaint)

        // Sublabel (City Name)
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(cleanSubLabel, 54f, 22f, namePaint)

        // Underline detail
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 8.5f
        }
        canvas.drawText("RouteMate Waypoint", 14f, 40f, detailPaint)

        return bitmap
    }

    /**
     * Compact, non-overlapping Meeting Point pin (tap marker for full details).
     */
    fun getCompactMeetingPointPin(context: Context, isConfirmed: Boolean): Icon {
        val cacheKey = "compact_mp_pin_$isConfirmed"
        iconCache.get(cacheKey)?.let { return it }

        val bitmap = getCompactMeetingPointBitmap(isConfirmed)
        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }

    /**
     * Compact directional rider dot/arrow with short name pill (greyed when offline).
     */
    fun getCompactRiderMarker(
        context: Context,
        shortName: String,
        bearing: Float,
        isOnline: Boolean,
        type: RiderMarkerType
    ): Icon {
        val cleanName = if (shortName.length > 8) shortName.take(7) + "…" else shortName
        val roundedBearing = ((bearing / 10f).toInt() * 10).toFloat()
        val cacheKey = "compact_rider_${cleanName}_${roundedBearing}_${isOnline}_$type"
        iconCache.get(cacheKey)?.let { return it }

        val width = 110
        val height = 96
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = width / 2f
        val cy = 34f

        val dotColor = if (!isOnline) {
            Color.parseColor("#64748B")
        } else when (type) {
            RiderMarkerType.CURRENT_USER -> Color.parseColor("#00E5FF")
            RiderMarkerType.PARTNER_ORANGE -> Color.parseColor("#FF9100")
            RiderMarkerType.PARTNER_GREEN -> Color.parseColor("#10B981")
            RiderMarkerType.PARTNER_PURPLE -> Color.parseColor("#A855F7")
            RiderMarkerType.PARTNER_CYAN -> Color.parseColor("#06B6D4")
            RiderMarkerType.PARTNER_PINK -> Color.parseColor("#EC4899")
            RiderMarkerType.PARTNER_AMBER -> Color.parseColor("#F59E0B")
        }

        canvas.drawCircle(cx, cy, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawCircle(cx, cy, 16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })

        canvas.save()
        canvas.rotate(roundedBearing, cx, cy)
        val arrow = Path().apply {
            moveTo(cx, cy - 10f)
            lineTo(cx + 7f, cy + 7f)
            lineTo(cx, cy + 3f)
            lineTo(cx - 7f, cy + 7f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") })
        canvas.restore()

        val pillRect = RectF(10f, 60f, width - 10f, 84f)
        canvas.drawRoundRect(
            pillRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E60F172A") }
        )
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isOnline) Color.WHITE else Color.parseColor("#CBD5E1")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(if (isOnline) cleanName else "$cleanName (Off)", cx, 77f, namePaint)

        val icon = IconFactory.getInstance(context).fromBitmap(bitmap)
        iconCache.put(cacheKey, icon)
        return icon
    }
}

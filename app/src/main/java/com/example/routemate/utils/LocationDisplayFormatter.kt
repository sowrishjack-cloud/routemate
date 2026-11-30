package com.example.routemate.utils

import com.example.routemate.data.remote.DynamicRoutingEngine

object LocationDisplayFormatter {
    private val COORDINATE_PATTERN = Regex(
        """^\s*(?:gps\s*[:=]?\s*)?(?:lat(?:itude)?\s*[:=]?\s*)?(-?\d{1,2}\.\d{2,})\s*[,;\s]+\s*(?:lng|lon|longitude)?\s*[:=]?\s*(-?\d{1,3}\.\d{2,})\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val EMBEDDED_COORDINATE_PATTERN = Regex(
        """\b(?:lat(?:itude)?\s*[:=]?\s*)?-?\d{1,2}\.\d{3,}\s*[,;\s]+\s*(?:lng|lon|longitude)?\s*[:=]?\s*-?\d{1,3}\.\d{3,}\b""",
        RegexOption.IGNORE_CASE
    )
    private val BARE_NUMERIC_ID = Regex("""^\d+$""")
    private val GENERIC_ADMIN_DIVISION = Regex(
        """^(?:(?:municipal\s+)?ward|zone|division|circle|block)\s*[-#]?\s*\d+[a-z]?$|^(?:central|north|south|east|west|northeast|northwest|southeast|southwest)\s+zone$""",
        RegexOption.IGNORE_CASE
    )

    fun isGenericAdminDivision(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.isNotEmpty() && GENERIC_ADMIN_DIVISION.matches(clean)
    }

    fun parseCoordinates(raw: String?): Pair<Double, Double>? {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return null
        val match = COORDINATE_PATTERN.matchEntire(clean) ?: return null
        val lat = match.groupValues[1].toDoubleOrNull() ?: return null
        val lon = match.groupValues[2].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0 || (lat == 0.0 && lon == 0.0)) {
            return null
        }
        return lat to lon
    }

    fun isCoordinateOrIdString(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return false
        if (parseCoordinates(clean) != null) return true
        return BARE_NUMERIC_ID.matches(clean)
    }

    fun sanitizePlace(
        raw: String?,
        fallback: String = "Starting location unavailable"
    ): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("Location Not Specified", ignoreCase = true)) {
            return fallback
        }
        if (isCoordinateOrIdString(trimmed)) {
            return fallback
        }
        val stripped = EMBEDDED_COORDINATE_PATTERN.replace(trimmed, "")
            .trim(' ', ',', '-', ':', ';')
        if (stripped.isNotEmpty() && !isCoordinateOrIdString(stripped)) {
            return formatReadableCasing(stripped)
        }
        return fallback
    }

    private fun formatReadableCasing(text: String): String {
        if (text == text.lowercase() && text.all { it.isLetter() || it.isWhitespace() }) {
            return text.split(Regex("\\s+"))
                .filter { it.isNotEmpty() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch -> ch.uppercase() }
                }
        }
        return text
    }

    fun formatRoute(
        start: String?,
        dest: String?,
        rawRoute: String? = null,
        startFallback: String = "Starting location unavailable",
        destFallback: String = "Destination unavailable"
    ): String {
        var startCandidate = start?.trim().orEmpty()
        var destCandidate = dest?.trim().orEmpty()
        val routeCandidate = rawRoute?.trim().orEmpty()

        if (routeCandidate.contains("→")) {
            val parts = routeCandidate.split("→", limit = 2)
            if (startCandidate.isEmpty()) startCandidate = parts.getOrNull(0)?.trim().orEmpty()
            if (destCandidate.isEmpty()) destCandidate = parts.getOrNull(1)?.trim().orEmpty()
        } else if (routeCandidate.contains(" - ")) {
            val parts = routeCandidate.split(" - ", limit = 2)
            if (startCandidate.isEmpty()) startCandidate = parts.getOrNull(0)?.trim().orEmpty()
            if (destCandidate.isEmpty()) destCandidate = parts.getOrNull(1)?.trim().orEmpty()
        }

        val cleanStart = sanitizePlace(startCandidate, startFallback)
        val cleanDest = sanitizePlace(destCandidate, destFallback)
        return "$cleanStart → $cleanDest"
    }

    suspend fun resolvePlaceName(
        raw: String?,
        fallback: String = "Starting location unavailable"
    ): String {
        val coords = parseCoordinates(raw)
        if (coords != null) {
            val resolved = DynamicRoutingEngine.reverseGeocode(coords.first, coords.second, fallback)
            return if (isCoordinateOrIdString(resolved)) fallback else resolved
        }
        return sanitizePlace(raw, fallback)
    }
}

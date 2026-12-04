package com.example.routemate.utils

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class NumberPlateOcrResult(
    val detectedPlate: String,
    val normalizedPlate: String,
    val rawText: String,
    val isValidIndianFormat: Boolean
)

/**
 * On-device ML Kit OCR helper for extracting and normalizing Indian motorcycle registration numbers.
 */
object NumberPlateOcrHelper {

    private val STANDARD_INDIA_REGEX = Regex("^[A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{4}$")
    private val BH_SERIES_REGEX = Regex("^[0-9]{2}BH[0-9]{4}[A-Z]{1,2}$")

    fun normalizePlate(raw: String): String {
        return raw.uppercase().replace(Regex("[^A-Z0-9]"), "")
    }

    fun isValidIndianPlate(normalized: String): Boolean {
        return STANDARD_INDIA_REGEX.matches(normalized) || BH_SERIES_REGEX.matches(normalized)
    }

    fun formatPlate(normalized: String): String {
        val m = Regex("^([A-Z]{2})([0-9]{2})([A-Z]{1,3})([0-9]{4})$").find(normalized)
        return if (m != null) {
            "${m.groupValues[1]} ${m.groupValues[2]} ${m.groupValues[3]} ${m.groupValues[4]}"
        } else {
            normalized
        }
    }

    private fun cleanTokenAndExtractCandidates(rawText: String): List<String> {
        val cleaned = rawText.uppercase()
            .replace("IND", " ")
            .replace("INDIA", " ")
        val lines = cleaned.split('\n', '\r')
            .map { it.replace(Regex("[^A-Z0-9]"), "") }
            .filter { it.length >= 2 }

        val candidates = mutableListOf<String>()
        // Single-line candidates
        candidates.addAll(lines)
        // Two-line motorcycle plates (e.g. "TN 01" on top, "AB 1234" on bottom)
        for (i in 0 until lines.size - 1) {
            candidates.add(lines[i] + lines[i + 1])
        }
        // Full joined alphanumeric string
        candidates.add(cleaned.replace(Regex("[^A-Z0-9]"), ""))
        return candidates.distinct()
    }

    private fun tryFixOcrConfusions(candidate: String): String {
        if (candidate.length < 8 || candidate.length > 11) return candidate
        // Standard 10-char plate: LL DD LL DDDD
        if (candidate.length == 10) {
            val chars = candidate.toCharArray()
            for (i in 0..1) chars[i] = toLetter(chars[i])
            for (i in 2..3) chars[i] = toDigit(chars[i])
            for (i in 4..5) chars[i] = toLetter(chars[i])
            for (i in 6..9) chars[i] = toDigit(chars[i])
            return String(chars)
        }
        return candidate
    }

    private fun toDigit(c: Char): Char = when (c) {
        'O', 'Q', 'D' -> '0'
        'I', 'L' -> '1'
        'Z' -> '2'
        'S' -> '5'
        'G' -> '6'
        'B' -> '8'
        else -> c
    }

    private fun toLetter(c: Char): Char = when (c) {
        '0' -> 'O'
        '1' -> 'I'
        '2' -> 'Z'
        '5' -> 'S'
        '8' -> 'B'
        else -> c
    }

    suspend fun extractNumberPlate(context: Context, imageUri: Uri): Result<NumberPlateOcrResult> {
        return try {
            val image = InputImage.fromFilePath(context, imageUri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

            val rawText = suspendCancellableCoroutine<String> { cont ->
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText.text)
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) cont.resume("")
                    }
            }
            recognizer.close()

            val candidates = cleanTokenAndExtractCandidates(rawText)
            var matchedNorm: String? = null

            // Pass 1: exact Indian plate regex inside any candidate
            val embeddedRegex = Regex("([A-Z]{2}[0-9]{1,2}[A-Z]{0,3}[0-9]{4}|[0-9]{2}BH[0-9]{4}[A-Z]{1,2})")
            for (cand in candidates) {
                val m = embeddedRegex.find(cand)
                if (m != null) {
                    matchedNorm = m.value
                    break
                }
            }

            // Pass 2: try common OCR O/0, I/1, B/8 fixes
            if (matchedNorm == null) {
                for (cand in candidates) {
                    val fixed = tryFixOcrConfusions(cand)
                    if (isValidIndianPlate(fixed)) {
                        matchedNorm = fixed
                        break
                    }
                }
            }

            val finalNorm = matchedNorm ?: normalizePlate(rawText).take(10)
            val valid = isValidIndianPlate(finalNorm)
            Result.success(
                NumberPlateOcrResult(
                    detectedPlate = if (valid) formatPlate(finalNorm) else finalNorm,
                    normalizedPlate = finalNorm,
                    rawText = rawText.trim(),
                    isValidIndianFormat = valid
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

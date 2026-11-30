package com.example.routemate.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.FaceDetector
import android.net.Uri
import kotlin.math.sqrt

data class OnDeviceFaceCheckResult(
    val status: String,
    val similarityScore: Double?,
    val summary: String
)

/**
 * Performs optional on-device pre-screening of ID card portrait and selfie using Android's
 * built-in FaceDetector API plus normalized grayscale crop similarity.
 * Advisory only: never auto-approves verification.
 */
object OnDeviceFaceCheckHelper {

    fun compareSelfieAndId(context: Context, idUri: Uri?, selfieUri: Uri?): OnDeviceFaceCheckResult {
        if (idUri == null || selfieUri == null) {
            return OnDeviceFaceCheckResult(
                status = "photos_incomplete",
                similarityScore = null,
                summary = "Select both ID document and selfie photos to run on-device face pre-check."
            )
        }
        return try {
            val idBmp = loadScaledBitmap(context, idUri, 320) ?: return OnDeviceFaceCheckResult("decode_failed", null, "Could not decode ID image.")
            val selfieBmp = loadScaledBitmap(context, selfieUri, 320) ?: return OnDeviceFaceCheckResult("decode_failed", null, "Could not decode selfie image.")

            val idCrop = extractFaceOrCenterCrop(idBmp)
            val selfieCrop = extractFaceOrCenterCrop(selfieBmp)

            val idFaces = countFaces(idBmp)
            val selfieFaces = countFaces(selfieBmp)

            val sim = cosineSimilarity(toGrayVector(idCrop), toGrayVector(selfieCrop))
            val pct = (sim * 100.0).coerceIn(10.0, 99.0)

            val status = when {
                selfieFaces == 0 -> "no_face_in_selfie"
                idFaces == 0 -> "id_face_not_clear"
                pct >= 62.0 -> "matched_advisory"
                else -> "low_similarity_review"
            }

            val summary = when (status) {
                "matched_advisory" -> "On-device face check: Selfie & ID aligned (~${pct.toInt()}% visual similarity). Sent for admin confirmation."
                "no_face_in_selfie" -> "No clear face detected in selfie photo. You can retake or submit for manual admin review."
                "id_face_not_clear" -> "Face on ID photo not clearly detected on-device (~${pct.toInt()}% crop score). Manual admin review still works."
                else -> "Low visual match (~${pct.toInt()}%). Admin will verify manually."
            }

            OnDeviceFaceCheckResult(status = status, similarityScore = pct, summary = summary)
        } catch (t: Throwable) {
            OnDeviceFaceCheckResult(
                status = "check_error",
                similarityScore = null,
                summary = "On-device check unavailable (${t.localizedMessage ?: "error"}). Manual admin review works."
            )
        }
    }

    private fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val ratio = maxOf(raw.width, raw.height).toFloat() / maxDim.toFloat()
        val w = if (ratio > 1f) (raw.width / ratio).toInt().coerceAtLeast(32) else raw.width
        val h = if (ratio > 1f) (raw.height / ratio).toInt().coerceAtLeast(32) else raw.height
        val evenW = if (w % 2 == 1) w - 1 else w
        val scaled = Bitmap.createScaledBitmap(raw, evenW.coerceAtLeast(32), h.coerceAtLeast(32), true)
        return scaled.copy(Bitmap.Config.RGB_565, false)
    }

    private fun countFaces(bmp565: Bitmap): Int {
        val faces = arrayOfNulls<FaceDetector.Face>(2)
        val detector = FaceDetector(bmp565.width, bmp565.height, 2)
        return detector.findFaces(bmp565, faces)
    }

    private fun extractFaceOrCenterCrop(bmp565: Bitmap): Bitmap {
        val faces = arrayOfNulls<FaceDetector.Face>(1)
        val detector = FaceDetector(bmp565.width, bmp565.height, 1)
        val found = detector.findFaces(bmp565, faces)
        if (found > 0 && faces[0] != null) {
            val mid = android.graphics.PointF()
            faces[0]!!.getMidPoint(mid)
            val eye = faces[0]!!.eyesDistance().coerceAtLeast(16f)
            val half = (eye * 1.6f).toInt()
            val x = (mid.x - half).toInt().coerceIn(0, bmp565.width - 16)
            val y = (mid.y - half).toInt().coerceIn(0, bmp565.height - 16)
            val w = (half * 2).coerceAtMost(bmp565.width - x).coerceAtLeast(16)
            val h = (half * 2).coerceAtMost(bmp565.height - y).coerceAtLeast(16)
            return Bitmap.createBitmap(bmp565, x, y, w, h)
        }
        val size = minOf(bmp565.width, bmp565.height) / 2
        return Bitmap.createBitmap(
            bmp565,
            (bmp565.width - size) / 2,
            (bmp565.height - size) / 2,
            size.coerceAtLeast(16),
            size.coerceAtLeast(16)
        )
    }

    private fun toGrayVector(bmp: Bitmap): DoubleArray {
        val resized = Bitmap.createScaledBitmap(bmp, 16, 16, true)
        val vec = DoubleArray(256)
        var mean = 0.0
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val px = resized.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val gray = 0.299 * r + 0.587 * g + 0.114 * b
                vec[y * 16 + x] = gray
                mean += gray
            }
        }
        mean /= 256.0
        for (i in vec.indices) vec[i] -= mean
        return vec
    }

    private fun cosineSimilarity(a: DoubleArray, b: DoubleArray): Double {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom > 1e-6) ((dot / denom + 1.0) / 2.0) else 0.5
    }
}

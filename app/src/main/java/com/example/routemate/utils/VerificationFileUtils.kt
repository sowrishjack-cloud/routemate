package com.example.routemate.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

data class PreparedVerificationFile(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localUri: Uri
)

object VerificationFileUtils {
    const val MAX_FILE_SIZE_BYTES: Long = 8L * 1024L * 1024L // 8 MB

    private val ALLOWED_DOC_MIMES = setOf(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "image/webp"
    )

    private val ALLOWED_IMAGE_MIMES = setOf(
        "image/jpeg",
        "image/png",
        "image/webp"
    )

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "verification_captures").apply { mkdirs() }
        val file = File(dir, "selfie_capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun prepareFileFromUri(
        context: Context,
        uri: Uri,
        allowPdf: Boolean,
        slotKey: String
    ): Result<PreparedVerificationFile> {
        return try {
            val resolver = context.contentResolver

            var displayName = queryDisplayName(context, uri)
            var reportedSize = queryFileSize(context, uri)

            if (reportedSize > MAX_FILE_SIZE_BYTES) {
                return Result.failure(
                    IllegalArgumentException("File exceeds the 8 MB limit (${formatFileSize(reportedSize)}). Please choose a smaller file.")
                )
            }

            var mime = normalizeMime(resolver.getType(uri))
            if (mime.isBlank() || mime == "application/octet-stream") {
                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                mime = when (ext) {
                    "pdf" -> "application/pdf"
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> mime
                }
            }

            val uploadDir = File(context.cacheDir, "verification_uploads").apply { mkdirs() }
            val tempFile = File(uploadDir, "${slotKey}_${System.currentTimeMillis()}.tmp")

            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_FILE_SIZE_BYTES) {
                            tempFile.delete()
                            return Result.failure(
                                IllegalArgumentException("File exceeds the 8 MB maximum allowed size. Please pick a compressed document or photo.")
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return Result.failure(IOException("Unable to read the selected file from device storage."))

            if (totalBytes <= 0L) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Selected file is empty (0 bytes)."))
            }

            // Verify actual file header bytes
            val detectedMime = sniffMimeFromHeader(tempFile) ?: mime
            val allowed = if (allowPdf) ALLOWED_DOC_MIMES else ALLOWED_IMAGE_MIMES
            if (detectedMime !in allowed) {
                tempFile.delete()
                val msg = if (allowPdf) {
                    "Unsupported file format ($detectedMime). Please choose a PDF, JPG, PNG, or WEBP file."
                } else {
                    "Unsupported photo format ($detectedMime). Please choose or capture a JPG, PNG, or WEBP image."
                }
                return Result.failure(IllegalArgumentException(msg))
            }

            val ext = extensionForMime(detectedMime)
            if (displayName.isBlank()) {
                displayName = "${slotKey}_${System.currentTimeMillis()}.$ext"
            } else if (!displayName.contains('.')) {
                displayName = "$displayName.$ext"
            }

            val finalFile = File(uploadDir, "${slotKey}_${System.currentTimeMillis()}.$ext")
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", finalFile)
            Result.success(
                PreparedVerificationFile(
                    file = finalFile,
                    displayName = displayName,
                    mimeType = detectedMime,
                    sizeBytes = totalBytes,
                    localUri = contentUri
                )
            )
        } catch (t: Throwable) {
            Result.failure(Exception(t.localizedMessage ?: "Failed to prepare selected file", t))
        }
    }

    fun renderPdfFirstPage(file: File, targetWidthPx: Int = 900): Bitmap? {
        if (!file.exists() || !file.isFile) return null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val ratio = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                        val w = targetWidthPx.coerceIn(240, 1400)
                        val h = (page.height * ratio).toInt().coerceIn(240, 1800)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun openFileWithExternalViewer(context: Context, file: File, mimeType: String): Boolean {
        return try {
            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes <= 0L -> "0 KB"
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            return File(uri.path ?: "").name
        }
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else ""
            } ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return File(uri.path ?: "").length()
        }
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && cursor.moveToFirst() && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
            } ?: -1L
        } catch (_: Throwable) {
            -1L
        }
    }

    private fun normalizeMime(raw: String?): String {
        val clean = (raw ?: "").lowercase(Locale.US).substringBefore(';').trim()
        return when (clean) {
            "image/jpg", "image/pjpeg" -> "image/jpeg"
            else -> clean
        }
    }

    private fun sniffMimeFromHeader(file: File): String? {
        val header = ByteArray(12)
        val count = try {
            file.inputStream().use { it.read(header) }
        } catch (_: Throwable) {
            return null
        }
        if (count >= 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte()
        ) {
            return "application/pdf"
        }
        if (count >= 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()) {
            return "image/jpeg"
        }
        if (count >= 8 && header[0] == 0x89.toByte() && header[1] == 'P'.code.toByte() &&
            header[2] == 'N'.code.toByte() && header[3] == 'G'.code.toByte()
        ) {
            return "image/png"
        }
        if (count >= 12 &&
            header[0] == 'R'.code.toByte() && header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() && header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() && header[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    fun extensionForMime(mime: String): String {
        return when (mime.lowercase(Locale.US)) {
            "application/pdf" -> "pdf"
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
        }
    }
}

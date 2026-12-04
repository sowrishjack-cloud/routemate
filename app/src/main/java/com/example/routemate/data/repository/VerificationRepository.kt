package com.example.routemate.data.repository

import android.content.Context
import com.example.routemate.data.remote.AdminRejectRequest
import com.example.routemate.data.remote.AdminVerificationsResponseDto
import com.example.routemate.data.remote.ApiConstants
import com.example.routemate.data.remote.CheckVehicleNumberRequest
import com.example.routemate.data.remote.CheckVehicleNumberResponseDto
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.data.remote.VerificationDocumentDto
import com.example.routemate.data.remote.VerificationStatusDto
import com.example.routemate.data.remote.VerifyNumberPlateRequest
import com.example.routemate.data.remote.VerifyNumberPlateResponseDto
import com.example.routemate.utils.PreparedVerificationFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import retrofit2.HttpException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ProgressRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val onProgress: (Float) -> Unit
) : RequestBody() {

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = contentLength().coerceAtLeast(1L)
        val buffer = ByteArray(8192)
        var uploaded = 0L
        var lastReported = -1
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                sink.write(buffer, 0, read)
                uploaded += read
                val pct = ((uploaded * 100L) / total).toInt().coerceIn(0, 100)
                if (pct != lastReported && (pct - lastReported >= 4 || pct == 100)) {
                    lastReported = pct
                    onProgress(uploaded.toFloat() / total.toFloat())
                }
            }
        }
    }
}

class VerificationRepository {

    suspend fun getStatus(): Result<VerificationStatusDto> = withContext(Dispatchers.IO) {
        try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getVerificationStatus()
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to get verification status"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Unable to reach server to check verification status"), e))
        }
    }

    suspend fun uploadDocument(
        docSlot: String,
        documentType: String,
        file: File,
        originalFilename: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): Result<VerificationDocumentDto> = withContext(Dispatchers.IO) {
        try {
            val apiService = RetrofitClient.getUploadApiService()
            val slotPart = docSlot.toRequestBody("text/plain".toMediaType())
            val typePart = documentType.toRequestBody("text/plain".toMediaType())
            val progressBody = ProgressRequestBody(
                file = file,
                contentType = mimeType.toMediaTypeOrNull(),
                onProgress = onProgress
            )
            val filePart = MultipartBody.Part.createFormData("file", originalFilename, progressBody)
            val response = apiService.uploadVerificationDocument(slotPart, typePart, filePart)
            if (response.isSuccess && response.data != null) {
                onProgress(1f)
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Document upload failed"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Network error while uploading document. Check your connection and retry."), e))
        }
    }

    suspend fun deleteDocument(docId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = RetrofitClient.getApiService().deleteVerificationDocument(docId)
            if (response.isSuccess) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.message ?: "Could not delete document"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Failed to delete document"), e))
        }
    }

    suspend fun submitVerificationMultipart(
        fullName: String,
        documentType: String,
        licenseNumber: String?,
        idDocumentId: Int?,
        vehicleRcId: Int?,
        selfieId: Int?,
        fallbackIdFile: PreparedVerificationFile? = null,
        fallbackRcFile: PreparedVerificationFile? = null,
        fallbackSelfieFile: PreparedVerificationFile? = null,
        faceCheckStatus: String,
        faceSimilarityScore: Double?,
        consentGiven: Boolean
    ): Result<VerificationStatusDto> = withContext(Dispatchers.IO) {
        try {
            val textType = "text/plain".toMediaType()
            val fields = linkedMapOf<String, RequestBody>(
                "full_name" to fullName.toRequestBody(textType),
                "document_type" to documentType.toRequestBody(textType),
                "face_check_status" to faceCheckStatus.toRequestBody(textType),
                "consent_given" to (if (consentGiven) "1" else "0").toRequestBody(textType)
            )
            if (!licenseNumber.isNullOrBlank()) {
                fields["license_number"] = licenseNumber.toRequestBody(textType)
            }
            if (idDocumentId != null && idDocumentId > 0) {
                fields["id_document_id"] = idDocumentId.toString().toRequestBody(textType)
            }
            if (vehicleRcId != null && vehicleRcId > 0) {
                fields["vehicle_rc_id"] = vehicleRcId.toString().toRequestBody(textType)
            }
            if (selfieId != null && selfieId > 0) {
                fields["selfie_id"] = selfieId.toString().toRequestBody(textType)
            }
            if (faceSimilarityScore != null) {
                fields["face_similarity_score"] = faceSimilarityScore.toString().toRequestBody(textType)
            }

            val fileParts = mutableListOf<MultipartBody.Part>()
            if (idDocumentId == null && fallbackIdFile != null && fallbackIdFile.file.exists()) {
                fileParts += MultipartBody.Part.createFormData(
                    "id_document",
                    fallbackIdFile.displayName,
                    fallbackIdFile.file.asRequestBody(fallbackIdFile.mimeType.toMediaTypeOrNull())
                )
            }
            if (vehicleRcId == null && fallbackRcFile != null && fallbackRcFile.file.exists()) {
                fileParts += MultipartBody.Part.createFormData(
                    "vehicle_rc",
                    fallbackRcFile.displayName,
                    fallbackRcFile.file.asRequestBody(fallbackRcFile.mimeType.toMediaTypeOrNull())
                )
            }
            if (selfieId == null && fallbackSelfieFile != null && fallbackSelfieFile.file.exists()) {
                fileParts += MultipartBody.Part.createFormData(
                    "selfie",
                    fallbackSelfieFile.displayName,
                    fallbackSelfieFile.file.asRequestBody(fallbackSelfieFile.mimeType.toMediaTypeOrNull())
                )
            }

            val apiService = RetrofitClient.getUploadApiService()
            val response = apiService.submitVerificationMultipart(fields, fileParts)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to submit verification"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Failed to submit verification. Check server connection and retry."), e))
        }
    }

    suspend fun downloadDocumentToPreviewCache(
        context: Context,
        doc: VerificationDocumentDto
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val previewDir = File(context.cacheDir, "verification_previews").apply { mkdirs() }
            val safeName = doc.originalFilename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "doc_${doc.id}" }
            val target = File(previewDir, "doc_${doc.id}_$safeName")
            if (target.exists() && target.length() > 0L) {
                return@withContext Result.success(target)
            }

            val relative = doc.fileUrl.ifBlank { "verification/documents/${doc.id}/file" }.removePrefix("/")
            val base = ApiConstants.BASE_URL.trimEnd('/')
            val url = if (relative.startsWith("http://") || relative.startsWith("https://")) {
                relative
            } else {
                "$base/$relative"
            }

            val client = RetrofitClient.getAuthenticatedHttpClient()
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${res.code} while downloading document"))
                }
                val body = res.body ?: return@withContext Result.failure(Exception("Empty response body"))
                FileOutputStream(target).use { out ->
                    body.byteStream().use { input ->
                        input.copyTo(out)
                    }
                }
            }
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to load document preview", e))
        }
    }

    suspend fun getAdminVerifications(statusFilter: String = "pending"): Result<AdminVerificationsResponseDto> = withContext(Dispatchers.IO) {
        try {
            val res = RetrofitClient.getApiService().getAdminVerifications(statusFilter)
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load admin verifications"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Unable to fetch admin verifications"), e))
        }
    }

    suspend fun approveVerification(id: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val res = RetrofitClient.getApiService().approveAdminVerification(id)
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Approval failed"))
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Failed to approve verification"), e))
        }
    }

    suspend fun rejectVerification(id: Int, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val res = RetrofitClient.getApiService().rejectAdminVerification(id, AdminRejectRequest(reason))
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Rejection failed"))
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Failed to reject verification"), e))
        }
    }

    suspend fun checkVehicleNumber(vehicleNumber: String): Result<CheckVehicleNumberResponseDto> = withContext(Dispatchers.IO) {
        try {
            val res = RetrofitClient.getApiService().checkVehicleNumber(CheckVehicleNumberRequest(vehicleNumber))
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Vehicle number check failed"))
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Vehicle number check failed"), e))
        }
    }

    suspend fun verifyNumberPlate(
        vehicleNumber: String,
        ocrExtractedNumber: String?,
        documentId: Int?,
        numberPlateImage: String? = null,
        manualReview: Boolean = false
    ): Result<VerifyNumberPlateResponseDto> = withContext(Dispatchers.IO) {
        try {
            val res = RetrofitClient.getApiService().verifyNumberPlate(
                VerifyNumberPlateRequest(
                    vehicleNumber = vehicleNumber,
                    ocrExtractedNumber = ocrExtractedNumber,
                    documentId = documentId,
                    numberPlateImage = numberPlateImage,
                    manualReview = manualReview
                )
            )
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Number plate verification failed"))
        } catch (e: Exception) {
            Result.failure(Exception(parseErrorMessage(e, "Number plate verification failed"), e))
        }
    }

    private fun parseErrorMessage(e: Exception, fallback: String): String {
        if (e is HttpException) {
            val raw = try {
                e.response()?.errorBody()?.string()
            } catch (_: Throwable) {
                null
            }
            if (!raw.isNullOrBlank()) {
                try {
                    val msg = JSONObject(raw).optString("message", "")
                    if (msg.isNotBlank()) return msg
                } catch (_: Throwable) {
                }
            }
            return "HTTP ${e.code()}: $fallback"
        }
        return e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
    }
}

package com.example.routemate.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.AdminVerificationSubmissionDto
import com.example.routemate.data.remote.VerificationDocumentDto
import com.example.routemate.data.remote.VerificationStatusDto
import com.example.routemate.data.repository.VerificationRepository
import com.example.routemate.utils.PreparedVerificationFile
import com.example.routemate.utils.VerificationFileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class VerificationSlot(val apiSlot: String, val defaultDocType: String, val allowPdf: Boolean) {
    DRIVING_LICENCE("driving_licence", "Driving Licence", true),
    MOTORCYCLE_RC("motorcycle_rc", "Motorcycle RC", true),
    SELFIE("selfie", "Selfie Photo", false),
    NUMBER_PLATE("number_plate", "Motorcycle Number Plate", false);

    companion object {
        fun fromApiSlot(slot: String): VerificationSlot? = entries.firstOrNull { it.apiSlot == slot }
    }
}

enum class AttachmentUploadStage {
    EMPTY,
    PREPARING,
    UPLOADING,
    UPLOADED,
    FAILED
}

data class AttachmentSlotState(
    val slot: VerificationSlot,
    val stage: AttachmentUploadStage = AttachmentUploadStage.EMPTY,
    val localUri: Uri? = null,
    val preparedFile: PreparedVerificationFile? = null,
    val displayName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long = 0L,
    val progress: Float = 0f,
    val serverDocId: Int? = null,
    val serverFileUrl: String? = null,
    val serverStatus: String? = null,
    val pdfThumbnail: Bitmap? = null,
    val errorMessage: String? = null
) {
    val isAttached: Boolean
        get() = stage == AttachmentUploadStage.PREPARING ||
            stage == AttachmentUploadStage.UPLOADING ||
            stage == AttachmentUploadStage.UPLOADED ||
            stage == AttachmentUploadStage.FAILED

    val isPdf: Boolean
        get() = mimeType.equals("application/pdf", ignoreCase = true) ||
            (displayName?.endsWith(".pdf", ignoreCase = true) == true)

    val isImage: Boolean
        get() = mimeType?.startsWith("image/", ignoreCase = true) == true
}

data class VerificationUiState(
    val status: VerificationStatusDto = VerificationStatusDto(),
    val drivingLicence: AttachmentSlotState = AttachmentSlotState(VerificationSlot.DRIVING_LICENCE),
    val motorcycleRc: AttachmentSlotState = AttachmentSlotState(VerificationSlot.MOTORCYCLE_RC),
    val selfie: AttachmentSlotState = AttachmentSlotState(VerificationSlot.SELFIE),
    val numberPlate: AttachmentSlotState = AttachmentSlotState(VerificationSlot.NUMBER_PLATE),
    val ocrExtractedPlate: String = "",
    val ocrRawText: String = "",
    val isRunningOcr: Boolean = false,
    val isVerifyingPlate: Boolean = false,
    val plateMessage: String? = null,
    val idPhotoUri: Uri? = null,
    val selfiePhotoUri: Uri? = null,
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    // Admin review panel state (only populated when backend reports is_admin = true)
    val adminSubmissions: List<AdminVerificationSubmissionDto> = emptyList(),
    val isLoadingAdmin: Boolean = false,
    val adminActionId: Int? = null,
    val adminMessage: String? = null,
    val downloadedAdminDocs: Map<Int, File> = emptyMap()
) {
    fun slotState(slot: VerificationSlot): AttachmentSlotState = when (slot) {
        VerificationSlot.DRIVING_LICENCE -> drivingLicence
        VerificationSlot.MOTORCYCLE_RC -> motorcycleRc
        VerificationSlot.SELFIE -> selfie
        VerificationSlot.NUMBER_PLATE -> numberPlate
    }
}

class VerificationViewModel(
    private val repository: VerificationRepository = VerificationRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(VerificationUiState())
    val uiState: StateFlow<VerificationUiState> = _uiState.asStateFlow()

    init {
        loadStatus(showLoader = true)
    }

    fun loadStatus(showLoader: Boolean = true, context: Context? = null) {
        if (showLoader) {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        }

        viewModelScope.launch {
            val result = repository.getStatus()
            result.fold(
                onSuccess = { data ->
                    _uiState.update { current ->
                        var next = current.copy(
                            status = data,
                            isLoading = false,
                            errorMessage = null
                        )
                        next = hydrateSlotsFromServer(next, data.documents)
                        next
                    }
                    if (context != null) {
                        data.documents.forEach { doc ->
                            prefetchDocumentPreview(context, doc)
                        }
                    }
                    if (data.isAdmin) {
                        loadAdminQueue(context = context)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.localizedMessage ?: "Failed to check verification status"
                        )
                    }
                }
            )
        }
    }

    private fun hydrateSlotsFromServer(
        state: VerificationUiState,
        serverDocs: List<VerificationDocumentDto>
    ): VerificationUiState {
        var dl = state.drivingLicence
        var rc = state.motorcycleRc
        var sf = state.selfie
        var np = state.numberPlate

        for (doc in serverDocs) {
            val slot = VerificationSlot.fromApiSlot(doc.docSlot) ?: continue
            val existing = when (slot) {
                VerificationSlot.DRIVING_LICENCE -> dl
                VerificationSlot.MOTORCYCLE_RC -> rc
                VerificationSlot.SELFIE -> sf
                VerificationSlot.NUMBER_PLATE -> np
            }
            // Don't clobber an active local retry/upload or matching already-cached doc
            if (existing.stage == AttachmentUploadStage.UPLOADING || existing.stage == AttachmentUploadStage.PREPARING) {
                continue
            }
            val keepLocalUri = if (existing.serverDocId == doc.id) existing.localUri else null
            val keepPrepared = if (existing.serverDocId == doc.id) existing.preparedFile else null
            val keepPdfThumb = if (existing.serverDocId == doc.id) existing.pdfThumbnail else null

            val updatedSlot = AttachmentSlotState(
                slot = slot,
                stage = AttachmentUploadStage.UPLOADED,
                localUri = keepLocalUri,
                preparedFile = keepPrepared,
                displayName = doc.originalFilename,
                mimeType = doc.mimeType,
                fileSizeBytes = doc.fileSize,
                progress = 1f,
                serverDocId = doc.id,
                serverFileUrl = doc.fileUrl,
                serverStatus = doc.status,
                pdfThumbnail = keepPdfThumb,
                errorMessage = null
            )

            when (slot) {
                VerificationSlot.DRIVING_LICENCE -> dl = updatedSlot
                VerificationSlot.MOTORCYCLE_RC -> rc = updatedSlot
                VerificationSlot.SELFIE -> sf = updatedSlot
                VerificationSlot.NUMBER_PLATE -> np = updatedSlot
            }
        }

        val nextIdUri = dl.localUri?.takeIf { dl.isImage } ?: state.idPhotoUri
        val nextSelfieUri = sf.localUri?.takeIf { sf.isImage } ?: state.selfiePhotoUri

        return state.copy(
            drivingLicence = dl,
            motorcycleRc = rc,
            selfie = sf,
            numberPlate = np,
            idPhotoUri = nextIdUri,
            selfiePhotoUri = nextSelfieUri
        )
    }

    private fun prefetchDocumentPreview(context: Context, doc: VerificationDocumentDto) {
        val slot = VerificationSlot.fromApiSlot(doc.docSlot) ?: return
        viewModelScope.launch {
            val fileRes = repository.downloadDocumentToPreviewCache(context, doc)
            fileRes.onSuccess { cachedFile ->
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachedFile)
                val pdfThumb = if (doc.mimeType.equals("application/pdf", ignoreCase = true)) {
                    withContext(Dispatchers.IO) { VerificationFileUtils.renderPdfFirstPage(cachedFile) }
                } else null
                val prepared = PreparedVerificationFile(
                    file = cachedFile,
                    displayName = doc.originalFilename,
                    mimeType = doc.mimeType,
                    sizeBytes = doc.fileSize,
                    localUri = uri
                )
                updateSlot(slot) { s ->
                    if (s.serverDocId == doc.id || s.serverDocId == null) {
                        s.copy(
                            localUri = uri,
                            preparedFile = prepared,
                            pdfThumbnail = pdfThumb ?: s.pdfThumbnail
                        )
                    } else s
                }
                _uiState.update { state ->
                    when {
                        slot == VerificationSlot.DRIVING_LICENCE && doc.mimeType.startsWith("image/") ->
                            state.copy(idPhotoUri = uri)
                        slot == VerificationSlot.SELFIE ->
                            state.copy(selfiePhotoUri = uri)
                        else -> state
                    }
                }
            }
        }
    }

    fun attachAndUploadFile(
        context: Context,
        slot: VerificationSlot,
        sourceUri: Uri,
        documentTypeLabel: String = slot.defaultDocType
    ) {
        updateSlot(slot) {
            it.copy(
                stage = AttachmentUploadStage.PREPARING,
                progress = 0f,
                errorMessage = null
            )
        }
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }

        viewModelScope.launch {
            val preparedRes = withContext(Dispatchers.IO) {
                VerificationFileUtils.prepareFileFromUri(
                    context = context,
                    uri = sourceUri,
                    allowPdf = slot.allowPdf,
                    slotKey = slot.apiSlot
                )
            }

            preparedRes.fold(
                onSuccess = { prepared ->
                    val pdfBmp = if (prepared.mimeType == "application/pdf") {
                        withContext(Dispatchers.IO) { VerificationFileUtils.renderPdfFirstPage(prepared.file) }
                    } else null

                    updateSlot(slot) {
                        AttachmentSlotState(
                            slot = slot,
                            stage = AttachmentUploadStage.UPLOADING,
                            localUri = prepared.localUri,
                            preparedFile = prepared,
                            displayName = prepared.displayName,
                            mimeType = prepared.mimeType,
                            fileSizeBytes = prepared.sizeBytes,
                            progress = 0.05f,
                            serverDocId = null,
                            serverFileUrl = null,
                            serverStatus = null,
                            pdfThumbnail = pdfBmp,
                            errorMessage = null
                        )
                    }

                    _uiState.update { state ->
                        when {
                            slot == VerificationSlot.DRIVING_LICENCE && prepared.mimeType.startsWith("image/") ->
                                state.copy(idPhotoUri = prepared.localUri)
                            slot == VerificationSlot.SELFIE ->
                                state.copy(selfiePhotoUri = prepared.localUri)
                            else -> state
                        }
                    }

                    performSlotUpload(slot, documentTypeLabel, prepared)
                },
                onFailure = { err ->
                    updateSlot(slot) {
                        it.copy(
                            stage = if (it.displayName != null) AttachmentUploadStage.FAILED else AttachmentUploadStage.EMPTY,
                            progress = 0f,
                            errorMessage = err.localizedMessage ?: "Invalid file selected"
                        )
                    }
                    _uiState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Could not attach selected file")
                    }
                }
            )
        }
    }

    fun attachAdditionalIdPhotoOnly(context: Context, uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                VerificationFileUtils.prepareFileFromUri(context, uri, allowPdf = false, slotKey = "id_preview")
            }
            res.onSuccess { prepared ->
                _uiState.update { it.copy(idPhotoUri = prepared.localUri) }
                // If Driving Licence is currently empty, also attach & upload it as the Driving Licence image
                val dl = _uiState.value.drivingLicence
                if (!dl.isAttached || dl.stage == AttachmentUploadStage.EMPTY) {
                    updateSlot(VerificationSlot.DRIVING_LICENCE) {
                        AttachmentSlotState(
                            slot = VerificationSlot.DRIVING_LICENCE,
                            stage = AttachmentUploadStage.UPLOADING,
                            localUri = prepared.localUri,
                            preparedFile = prepared,
                            displayName = prepared.displayName,
                            mimeType = prepared.mimeType,
                            fileSizeBytes = prepared.sizeBytes,
                            progress = 0.05f
                        )
                    }
                    performSlotUpload(VerificationSlot.DRIVING_LICENCE, "Driving Licence", prepared)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.localizedMessage ?: "Invalid ID photo") }
            }
        }
    }

    private suspend fun performSlotUpload(
        slot: VerificationSlot,
        documentTypeLabel: String,
        prepared: PreparedVerificationFile
    ): Boolean {
        val uploadRes = repository.uploadDocument(
            docSlot = slot.apiSlot,
            documentType = documentTypeLabel,
            file = prepared.file,
            originalFilename = prepared.displayName,
            mimeType = prepared.mimeType,
            onProgress = { pct ->
                updateSlot(slot) { cur ->
                    if (cur.stage == AttachmentUploadStage.UPLOADING) cur.copy(progress = pct) else cur
                }
            }
        )

        return uploadRes.fold(
            onSuccess = { doc ->
                updateSlot(slot) { cur ->
                    cur.copy(
                        stage = AttachmentUploadStage.UPLOADED,
                        progress = 1f,
                        serverDocId = doc.id,
                        serverFileUrl = doc.fileUrl,
                        serverStatus = doc.status,
                        errorMessage = null
                    )
                }
                true
            },
            onFailure = { err ->
                updateSlot(slot) { cur ->
                    cur.copy(
                        stage = AttachmentUploadStage.FAILED,
                        progress = 0f,
                        errorMessage = err.localizedMessage ?: "Upload failed. Tap Retry."
                    )
                }
                false
            }
        )
    }

    fun retrySlotUpload(slot: VerificationSlot, documentTypeLabel: String = slot.defaultDocType) {
        val current = _uiState.value.slotState(slot)
        val prepared = current.preparedFile ?: return
        updateSlot(slot) { it.copy(stage = AttachmentUploadStage.UPLOADING, progress = 0.05f, errorMessage = null) }
        viewModelScope.launch {
            performSlotUpload(slot, documentTypeLabel, prepared)
        }
    }

    fun removeAttachment(slot: VerificationSlot) {
        val existing = _uiState.value.slotState(slot)
        val docIdToDelete = existing.serverDocId?.takeIf { existing.serverStatus == "uploaded" }

        updateSlot(slot) { AttachmentSlotState(slot) }
        _uiState.update { state ->
            when (slot) {
                VerificationSlot.DRIVING_LICENCE -> state.copy(idPhotoUri = null)
                VerificationSlot.SELFIE -> state.copy(selfiePhotoUri = null)
                VerificationSlot.MOTORCYCLE_RC, VerificationSlot.NUMBER_PLATE -> state
            }
        }

        if (docIdToDelete != null) {
            viewModelScope.launch {
                repository.deleteDocument(docIdToDelete)
            }
        }
    }

    fun submitVerification(
        fullName: String,
        documentType: String,
        licenseNumber: String?,
        faceCheckStatus: String = "not_run",
        faceSimilarityScore: Double? = null,
        consentGiven: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val snapshot = _uiState.value
        val trimmedName = fullName.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Please enter your full legal name as shown on your Driving Licence.") }
            return
        }
        if (!snapshot.drivingLicence.isAttached) {
            _uiState.update { it.copy(errorMessage = "Please attach your Driving Licence / ID Document before submitting.") }
            return
        }
        if (!snapshot.selfie.isAttached) {
            _uiState.update { it.copy(errorMessage = "Please attach or capture your Selfie / Identity Photo before submitting.") }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }

        viewModelScope.launch {
            // Upload any pending or failed files first before submitting
            val pendingSlots = listOf(
                VerificationSlot.DRIVING_LICENCE to documentType,
                VerificationSlot.MOTORCYCLE_RC to "Motorcycle RC",
                VerificationSlot.SELFIE to "Selfie Photo"
            )
            for ((slot, docType) in pendingSlots) {
                val s = _uiState.value.slotState(slot)
                if (s.isAttached && s.serverDocId == null && s.preparedFile != null) {
                    updateSlot(slot) { it.copy(stage = AttachmentUploadStage.UPLOADING, progress = 0.05f, errorMessage = null) }
                    val ok = performSlotUpload(slot, docType, s.preparedFile)
                    if (!ok) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = _uiState.value.slotState(slot).errorMessage
                                    ?: "Failed to upload ${slot.defaultDocType}. Please retry."
                            )
                        }
                        return@launch
                    }
                }
            }

            val ready = _uiState.value
            val res = repository.submitVerificationMultipart(
                fullName = trimmedName,
                documentType = documentType,
                licenseNumber = licenseNumber?.takeIf { it.isNotBlank() },
                idDocumentId = ready.drivingLicence.serverDocId,
                vehicleRcId = ready.motorcycleRc.serverDocId,
                selfieId = ready.selfie.serverDocId,
                fallbackIdFile = ready.drivingLicence.preparedFile,
                fallbackRcFile = ready.motorcycleRc.preparedFile,
                fallbackSelfieFile = ready.selfie.preparedFile,
                faceCheckStatus = faceCheckStatus,
                faceSimilarityScore = faceSimilarityScore,
                consentGiven = consentGiven
            )

            res.fold(
                onSuccess = { updated ->
                    _uiState.update { cur ->
                        val next = cur.copy(
                            status = updated,
                            isSubmitting = false,
                            errorMessage = null,
                            successMessage = "Documents submitted! Your verification status is now Pending Verification."
                        )
                        hydrateSlotsFromServer(next, updated.documents)
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = error.localizedMessage ?: "Failed to submit verification"
                        )
                    }
                }
            )
        }
    }

    fun loadAdminQueue(statusFilter: String = "pending", context: Context? = null) {
        _uiState.update { it.copy(isLoadingAdmin = true) }
        viewModelScope.launch {
            val res = repository.getAdminVerifications(statusFilter)
            res.fold(
                onSuccess = { data ->
                    _uiState.update {
                        it.copy(
                            adminSubmissions = data.submissions,
                            isLoadingAdmin = false
                        )
                    }
                    if (context != null) {
                        data.submissions.flatMap { it.documents }.forEach { doc ->
                            prefetchAdminDoc(context, doc)
                        }
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingAdmin = false) }
                }
            )
        }
    }

    fun prefetchAdminDoc(context: Context, doc: VerificationDocumentDto) {
        if (_uiState.value.downloadedAdminDocs.containsKey(doc.id)) return
        viewModelScope.launch {
            repository.downloadDocumentToPreviewCache(context, doc).onSuccess { file ->
                _uiState.update {
                    it.copy(downloadedAdminDocs = it.downloadedAdminDocs + (doc.id to file))
                }
            }
        }
    }

    fun approveAdminSubmission(id: Int, context: Context? = null) {
        _uiState.update { it.copy(adminActionId = id, adminMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val res = repository.approveVerification(id)
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(adminActionId = null, adminMessage = "Submission #$id approved ✓") }
                    loadAdminQueue(context = context)
                    loadStatus(showLoader = false, context = context)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(adminActionId = null, errorMessage = err.localizedMessage ?: "Approval failed") }
                }
            )
        }
    }

    fun rejectAdminSubmission(id: Int, reason: String, context: Context? = null) {
        _uiState.update { it.copy(adminActionId = id, adminMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val res = repository.rejectVerification(id, reason.ifBlank { "Documents could not be verified. Please re-upload clearly." })
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(adminActionId = null, adminMessage = "Submission #$id rejected") }
                    loadAdminQueue(context = context)
                    loadStatus(showLoader = false, context = context)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(adminActionId = null, errorMessage = err.localizedMessage ?: "Rejection failed") }
                }
            )
        }
    }

    private fun updateSlot(slot: VerificationSlot, transform: (AttachmentSlotState) -> AttachmentSlotState) {
        _uiState.update { state ->
            when (slot) {
                VerificationSlot.DRIVING_LICENCE -> state.copy(drivingLicence = transform(state.drivingLicence))
                VerificationSlot.MOTORCYCLE_RC -> state.copy(motorcycleRc = transform(state.motorcycleRc))
                VerificationSlot.SELFIE -> state.copy(selfie = transform(state.selfie))
                VerificationSlot.NUMBER_PLATE -> state.copy(numberPlate = transform(state.numberPlate))
            }
        }
    }

    fun attachAndRunNumberPlateOcr(context: Context, sourceUri: Uri) {
        _uiState.update { it.copy(isRunningOcr = true, errorMessage = null, plateMessage = null) }
        attachAndUploadFile(
            context = context,
            slot = VerificationSlot.NUMBER_PLATE,
            sourceUri = sourceUri,
            documentTypeLabel = "Motorcycle Number Plate"
        )
        viewModelScope.launch {
            val ocrRes = withContext(Dispatchers.Default) {
                com.example.routemate.utils.NumberPlateOcrHelper.extractNumberPlate(context, sourceUri)
            }
            ocrRes.fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            isRunningOcr = false,
                            ocrExtractedPlate = res.detectedPlate,
                            ocrRawText = res.rawText,
                            plateMessage = if (res.isValidIndianFormat) {
                                "OCR detected: ${res.detectedPlate}. Please confirm or edit if needed."
                            } else if (res.detectedPlate.isNotBlank()) {
                                "OCR read '${res.detectedPlate}'. Please verify/correct to Indian format (e.g. TN 01 AB 1234)."
                            } else {
                                "Could not auto-read plate text. Please type your registration number below."
                            }
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isRunningOcr = false,
                            plateMessage = "OCR could not read image text. Please enter your registration number manually."
                        )
                    }
                }
            )
        }
    }

    fun verifyNumberPlate(vehicleNumberInput: String) {
        val norm = com.example.routemate.utils.NumberPlateOcrHelper.normalizePlate(vehicleNumberInput)
        if (!com.example.routemate.utils.NumberPlateOcrHelper.isValidIndianPlate(norm)) {
            _uiState.update {
                it.copy(errorMessage = "Invalid Indian vehicle registration format (e.g. TN 01 AB 1234, KA 03 MN 5678).")
            }
            return
        }
        val docId = _uiState.value.numberPlate.serverDocId
        val ocrHint = _uiState.value.ocrExtractedPlate.ifBlank { null }

        _uiState.update { it.copy(isVerifyingPlate = true, errorMessage = null, plateMessage = null) }
        viewModelScope.launch {
            val res = repository.verifyNumberPlate(
                vehicleNumber = vehicleNumberInput.trim(),
                ocrExtractedNumber = ocrHint,
                documentId = docId
            )
            res.fold(
                onSuccess = { data ->
                    _uiState.update {
                        it.copy(
                            isVerifyingPlate = false,
                            plateMessage = data.message ?: "Number plate text detected and saved.",
                            successMessage = data.statusLabel
                        )
                    }
                    loadStatus(showLoader = false)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isVerifyingPlate = false,
                            errorMessage = err.localizedMessage ?: "Number plate verification failed."
                        )
                    }
                }
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null, adminMessage = null, plateMessage = null) }
    }
}

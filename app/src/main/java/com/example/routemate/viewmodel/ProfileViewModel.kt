package com.example.routemate.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.ProfileDto
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.repository.ProfileRepository
import com.example.routemate.data.repository.ProfileValidationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class ProfileState(
    val photoUri: Uri? = null,
    val avatarUrl: String? = null,
    val themePreference: String = "system",
    val isUploadingPhoto: Boolean = false,
    val isEditing: Boolean = false,
    val isPreviewingPublic: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val profileCompleted: Boolean = false,

    // Personal Information (Required: fullName, email, phoneNumber, avatar/photoUri, cityState)
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val age: String = "",
    val cityState: String = "",
    val bio: String = "",

    // Motorcycle Information (All Required)
    val motorcycleBrand: String = "",
    val motorcycleModel: String = "",
    val motorcycleBrandModel: String = "",
    val motorcycleCc: String = "",
    val motorcycleRegistrationNumber: String = "",

    // Mandatory Number Plate Proof & OCR Verification
    val numberPlateImageUri: Uri? = null,
    val numberPlateImageUrl: String? = null,
    val numberPlateDocId: Int? = null,
    val numberPlateStatus: String = "not_uploaded", // not_uploaded, uploading, verified, pending, mismatch, failed
    val ocrExtractedPlate: String = "",
    val isUploadingNumberPlate: Boolean = false,
    val numberPlateMessage: String? = null,
    val numberPlateError: String? = null,

    // Riding Experience (All Required)
    val ridingExperience: String = "",
    val yearsExperience: String = "",
    val ridingStyles: List<String> = emptyList(),

    // Travel Preferences (Optional)
    val preferredDestinations: List<String> = emptyList(),
    val minBudget: String = "",
    val maxBudget: String = "",
    val preferredDuration: String = "",
    val typicalDistance: String = "",
    val preferredGroupSize: String = "",
    val isOpenToNewTeams: Boolean = true,
    val isWillingToMentor: Boolean = false,
    val preferredDepartureTime: String = "",
    val travelPace: String = "",
    val accommodationPreference: String = "",
    val startingCity: String = "",

    // Safety & Preferences
    val helmetGearConfirmed: Boolean = true,
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val preferredLanguage: String = "",
    val shareLiveLocation: Boolean = true,
    val agreeSafetyGuidelines: Boolean = true,

    // Validation & Messages
    val fieldErrors: Map<String, String> = emptyMap(),
    val validationError: String? = null,
    val successMessage: String? = null
) {
    val hasRealAvatar: Boolean
        get() = ProfileViewModel.isRealUploadedAvatar(avatarUrl, photoUri != null)

    val combinedMotorcycleDisplay: String
        get() = listOf(motorcycleBrand.trim(), motorcycleModel.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { motorcycleBrandModel.trim() }

    val completionPercentage: Int
        get() = ProfileViewModel.computeCompletionPercentage(this)
}

class ProfileViewModel(
    private val repository: ProfileRepository = ProfileRepository(),
    private val verificationRepository: com.example.routemate.data.repository.VerificationRepository =
        com.example.routemate.data.repository.VerificationRepository()
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileState())
    val uiState: StateFlow<ProfileState> = _uiState.asStateFlow()

    private var backupState: ProfileState = ProfileState()

    init {
        loadProfileFromBackend()
        SessionManager.getInstanceOrNull()?.let { sm ->
            viewModelScope.launch {
                var lastUserId = sm.getUserId()
                sm.userIdFlow.collect { newUserId ->
                    if (newUserId != lastUserId) {
                        lastUserId = newUserId
                        _uiState.value = ProfileState()
                        backupState = ProfileState()
                        if (newUserId > 0) {
                            loadProfileFromBackend()
                        }
                    }
                }
            }
        }
    }

    fun loadProfileFromBackend() {
        _uiState.update { it.copy(isLoading = true, validationError = null) }
        viewModelScope.launch {
            val result = repository.getProfile()
            result.fold(
                onSuccess = { dto ->
                    SessionManager.getInstanceOrNull()?.let { sm ->
                        sm.setProfileCompleted(dto.profileCompleted)
                        sm.updateUserSummary(dto.fullName, dto.email, dto.cityState)
                    }
                    _uiState.update { current ->
                        applyDtoToState(current, dto).copy(isLoading = false)
                    }
                    loadNumberPlateStatus()
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            validationError = error.localizedMessage
                        )
                    }
                }
            )
        }
    }

    private fun applyDtoToState(current: ProfileState, dto: ProfileDto): ProfileState {
        val (parsedBrand, parsedModel) = splitBrandModel(
            dto.motorcycleBrand,
            dto.motorcycleModel,
            dto.motorcycleBrandModel
        )
        val normalizedStyles = deduplicateList(dto.ridingStylesList ?: emptyList(), normalizeStyles = true)
        val normalizedDestinations = deduplicateList(dto.preferredDestinationsList ?: emptyList(), normalizeStyles = false)
        val cleanAvatar = dto.avatarUrl?.takeIf { !it.isBlank() && !it.startsWith("ic_avatar_") }
        val combinedBike = listOf(parsedBrand, parsedModel).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { dto.motorcycleBrandModel.orEmpty().trim() }

        return current.copy(
            fullName = dto.fullName.orEmpty().trim(),
            email = dto.email.orEmpty().trim(),
            phoneNumber = dto.phoneNumber.orEmpty().trim(),
            age = dto.age?.takeIf { it > 0 }?.toString() ?: "",
            cityState = dto.cityState.orEmpty().trim(),
            bio = dto.bio.orEmpty().trim(),
            motorcycleBrand = parsedBrand,
            motorcycleModel = parsedModel,
            motorcycleBrandModel = combinedBike,
            motorcycleCc = dto.motorcycleCc?.takeIf { it > 0 }?.toString() ?: "",
            motorcycleRegistrationNumber = dto.motorcycleRegistrationNumber.orEmpty().trim().uppercase(),
            ridingExperience = dto.ridingExperience.orEmpty().trim(),
            yearsExperience = dto.yearsExperience?.toString() ?: "",
            ridingStyles = normalizedStyles,
            preferredDestinations = normalizedDestinations,
            typicalDistance = dto.typicalDistance.orEmpty().trim(),
            preferredGroupSize = dto.preferredGroupSize.orEmpty().trim(),
            isOpenToNewTeams = (dto.isOpenToTeams ?: 1) == 1,
            isWillingToMentor = (dto.isWillingToMentor ?: 0) == 1,
            minBudget = dto.minBudget?.takeIf { it > 0 }?.toString() ?: "",
            maxBudget = dto.maxBudget?.takeIf { it > 0 }?.toString() ?: "",
            preferredDuration = dto.preferredDuration.orEmpty().trim(),
            preferredDepartureTime = dto.preferredDepartureTime.orEmpty().trim(),
            travelPace = dto.travelPace.orEmpty().trim(),
            accommodationPreference = dto.accommodationPreference.orEmpty().trim(),
            startingCity = dto.startingCity.orEmpty().trim(),
            helmetGearConfirmed = (dto.helmetGearConfirmed ?: 1) == 1,
            emergencyContactName = dto.emergencyContactName.orEmpty().trim(),
            emergencyContactPhone = dto.emergencyContactPhone.orEmpty().trim(),
            preferredLanguage = dto.preferredLanguage.orEmpty().trim(),
            shareLiveLocation = (dto.shareLiveLocation ?: 1) == 1,
            agreeSafetyGuidelines = (dto.agreeSafetyGuidelines ?: 1) == 1,
            avatarUrl = cleanAvatar,
            themePreference = dto.themePreference?.takeIf { it.isNotBlank() } ?: "system",
            profileCompleted = dto.profileCompleted
        )
    }

    fun onPhotoSelected(uri: Uri?) {
        _uiState.update {
            it.copy(
                photoUri = uri,
                successMessage = null,
                fieldErrors = it.fieldErrors - FIELD_AVATAR_URL
            )
        }
    }

    fun onPhotoSelected(context: Context, uri: Uri?) {
        if (uri == null) return
        _uiState.update {
            it.copy(
                photoUri = uri,
                isUploadingPhoto = true,
                successMessage = null,
                validationError = null,
                fieldErrors = it.fieldErrors - FIELD_AVATAR_URL
            )
        }

        viewModelScope.launch {
            try {
                val compressedBytes = withContext(Dispatchers.IO) {
                    readAndCompressImage(context, uri)
                }
                if (compressedBytes != null && compressedBytes.isNotEmpty()) {
                    val base64 = android.util.Base64.encodeToString(compressedBytes, android.util.Base64.NO_WRAP)
                    uploadBase64Photo(base64)
                } else {
                    _uiState.update {
                        it.copy(
                            isUploadingPhoto = false,
                            validationError = "Could not read selected image file. Please try another photo."
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        validationError = "Failed to upload photo: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun onCameraBitmapCaptured(bitmap: Bitmap?) {
        if (bitmap == null) return
        _uiState.update {
            it.copy(
                isUploadingPhoto = true,
                successMessage = null,
                validationError = null,
                fieldErrors = it.fieldErrors - FIELD_AVATAR_URL
            )
        }
        viewModelScope.launch {
            try {
                val base64 = withContext(Dispatchers.IO) {
                    val scaled = scaleBitmapIfNeeded(bitmap, 1024)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                }
                uploadBase64Photo(base64)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        validationError = "Failed to upload captured photo: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    private suspend fun uploadBase64Photo(base64: String) {
        val result = repository.uploadProfilePhoto(base64)
        result.fold(
            onSuccess = { res ->
                val storedPath = res.relativeUrl.ifBlank { res.url }
                _uiState.update {
                    it.copy(
                        avatarUrl = storedPath,
                        isUploadingPhoto = false,
                        fieldErrors = it.fieldErrors - FIELD_AVATAR_URL,
                        successMessage = "Profile photo uploaded successfully ✓"
                    )
                }
            },
            onFailure = { error ->
                _uiState.update {
                    it.copy(
                        isUploadingPhoto = false,
                        validationError = "Photo upload failed: ${error.localizedMessage ?: "Please try again."}"
                    )
                }
            }
        )
    }

    private fun readAndCompressImage(context: Context, uri: Uri): ByteArray? {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return raw
        val scaled = scaleBitmapIfNeeded(decoded, 1024)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }

    fun startEditing() {
        backupState = _uiState.value
        _uiState.update {
            it.copy(
                isEditing = true,
                successMessage = null,
                validationError = null,
                fieldErrors = emptyMap()
            )
        }
    }

    fun cancelEditing() {
        _uiState.value = backupState.copy(
            isEditing = false,
            validationError = null,
            successMessage = null,
            fieldErrors = emptyMap()
        )
    }

    fun togglePublicPreview(show: Boolean) {
        _uiState.update { it.copy(isPreviewingPublic = show) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(validationError = null, successMessage = null) }
    }

    fun loadNumberPlateStatus() {
        viewModelScope.launch {
            verificationRepository.getStatus().onSuccess { verStatus ->
                val vv = verStatus.vehicleVerification
                val plateStatus = when (vv?.numberPlateStatus?.lowercase()) {
                    "verified" -> "verified"
                    "pending", "text_detected" -> "pending"
                    "rejected" -> "failed"
                    else -> if (_uiState.value.numberPlateImageUri != null) _uiState.value.numberPlateStatus else "not_uploaded"
                }
                _uiState.update {
                    it.copy(
                        numberPlateImageUrl = vv?.numberPlateImage ?: it.numberPlateImageUrl,
                        numberPlateStatus = plateStatus,
                        ocrExtractedPlate = vv?.ocrExtractedNumber ?: it.ocrExtractedPlate
                    )
                }
            }
        }
    }

    fun uploadAndVerifyNumberPlateProof(context: Context, uri: Uri) {
        val enteredRegRaw = _uiState.value.motorcycleRegistrationNumber.trim()
        val enteredNorm = com.example.routemate.utils.NumberPlateOcrHelper.normalizePlate(enteredRegRaw)
        if (!isValidRegistrationNumber(enteredRegRaw)) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + (FIELD_MOTORCYCLE_REG to "Enter valid Registration Number (e.g. TN 01 AB 1234) before uploading proof."),
                    numberPlateError = "Please enter your valid Motorcycle Registration Number first."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                numberPlateImageUri = uri,
                numberPlateStatus = "uploading",
                isUploadingNumberPlate = true,
                numberPlateError = null,
                numberPlateMessage = "Validating and uploading number plate proof...",
                fieldErrors = it.fieldErrors - FIELD_NUMBER_PLATE_PROOF
            )
        }

        viewModelScope.launch {
            val preparedRes = withContext(Dispatchers.IO) {
                com.example.routemate.utils.VerificationFileUtils.prepareFileFromUri(
                    context = context,
                    uri = uri,
                    allowPdf = false,
                    slotKey = "number_plate"
                )
            }
            val prepared = preparedRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isUploadingNumberPlate = false,
                        numberPlateStatus = "failed",
                        numberPlateImageUri = null,
                        numberPlateMessage = null,
                        numberPlateError = err.localizedMessage ?: "Invalid image file. Please select a valid JPG, JPEG, or PNG."
                    )
                }
                return@launch
            }

            if (prepared.mimeType !in setOf("image/jpeg", "image/jpg", "image/png")) {
                _uiState.update {
                    it.copy(
                        isUploadingNumberPlate = false,
                        numberPlateStatus = "failed",
                        numberPlateImageUri = null,
                        numberPlateMessage = null,
                        numberPlateError = "Only JPG, JPEG, and PNG images are accepted for number plate proof."
                    )
                }
                return@launch
            }

            val uploadRes = verificationRepository.uploadDocument(
                docSlot = "number_plate",
                documentType = "Motorcycle Number Plate",
                file = prepared.file,
                originalFilename = prepared.displayName,
                mimeType = prepared.mimeType,
                onProgress = {}
            )

            val uploadedDoc = uploadRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isUploadingNumberPlate = false,
                        numberPlateStatus = "failed",
                        numberPlateMessage = null,
                        numberPlateError = err.localizedMessage ?: "Failed to upload number plate photo."
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    numberPlateDocId = uploadedDoc.id,
                    numberPlateImageUrl = uploadedDoc.fileUrl,
                    numberPlateMessage = "Running OCR to verify registration number..."
                )
            }

            val ocrRes = withContext(Dispatchers.Default) {
                com.example.routemate.utils.NumberPlateOcrHelper.extractNumberPlate(context, uri)
            }
            val ocrData = ocrRes.getOrNull()
            val ocrNorm = ocrData?.normalizedPlate.orEmpty()
            val ocrDisplay = ocrData?.detectedPlate.orEmpty()

            if (ocrNorm.isNotBlank() && ocrNorm == enteredNorm) {
                val verifyRes = verificationRepository.verifyNumberPlate(
                    vehicleNumber = enteredRegRaw,
                    ocrExtractedNumber = ocrNorm,
                    documentId = uploadedDoc.id,
                    manualReview = false
                )
                verifyRes.fold(
                    onSuccess = { data ->
                        _uiState.update {
                            it.copy(
                                isUploadingNumberPlate = false,
                                numberPlateStatus = "verified",
                                ocrExtractedPlate = ocrDisplay,
                                numberPlateError = null,
                                numberPlateMessage = data.message ?: "Number plate verified! Matches $ocrDisplay.",
                                fieldErrors = it.fieldErrors - FIELD_NUMBER_PLATE_PROOF
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isUploadingNumberPlate = false,
                                numberPlateStatus = "failed",
                                ocrExtractedPlate = ocrDisplay,
                                numberPlateMessage = null,
                                numberPlateError = err.localizedMessage ?: "Number plate verification failed."
                            )
                        }
                    }
                )
            } else if (ocrData?.isValidIndianFormat == true && ocrNorm != enteredNorm) {
                _uiState.update {
                    it.copy(
                        isUploadingNumberPlate = false,
                        numberPlateStatus = "mismatch",
                        ocrExtractedPlate = ocrDisplay,
                        numberPlateMessage = null,
                        numberPlateError = "OCR extracted '$ocrDisplay' which does not match entered '$enteredRegRaw'. Upload a clearer photo or request manual review."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isUploadingNumberPlate = false,
                        numberPlateStatus = "low_confidence",
                        ocrExtractedPlate = ocrDisplay,
                        numberPlateMessage = "OCR could not clearly read the plate. Retake a clearer photo or request manual review.",
                        numberPlateError = null
                    )
                }
            }
        }
    }

    fun requestManualNumberPlateReview() {
        val state = _uiState.value
        val regRaw = state.motorcycleRegistrationNumber.trim()
        val docId = state.numberPlateDocId
        if (!isValidRegistrationNumber(regRaw) || (docId == null && state.numberPlateImageUrl.isNullOrBlank())) {
            _uiState.update { it.copy(numberPlateError = "Please upload a number plate photo first.") }
            return
        }
        _uiState.update { it.copy(isUploadingNumberPlate = true, numberPlateError = null) }
        viewModelScope.launch {
            val res = verificationRepository.verifyNumberPlate(
                vehicleNumber = regRaw,
                ocrExtractedNumber = state.ocrExtractedPlate.ifBlank { null },
                documentId = docId,
                numberPlateImage = state.numberPlateImageUrl,
                manualReview = true
            )
            res.fold(
                onSuccess = { data ->
                    _uiState.update {
                        it.copy(
                            isUploadingNumberPlate = false,
                            numberPlateStatus = "pending",
                            numberPlateError = null,
                            numberPlateMessage = data.message ?: "Submitted for manual review.",
                            fieldErrors = it.fieldErrors - FIELD_NUMBER_PLATE_PROOF
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isUploadingNumberPlate = false,
                            numberPlateError = err.localizedMessage ?: "Could not submit for manual review."
                        )
                    }
                }
            )
        }
    }

    fun removeNumberPlateProof() {
        val docId = _uiState.value.numberPlateDocId
        _uiState.update {
            it.copy(
                numberPlateImageUri = null,
                numberPlateImageUrl = null,
                numberPlateDocId = null,
                numberPlateStatus = "not_uploaded",
                ocrExtractedPlate = "",
                numberPlateMessage = null,
                numberPlateError = null
            )
        }
        if (docId != null) {
            viewModelScope.launch { verificationRepository.deleteDocument(docId) }
        }
    }

    fun saveProfile(onCompleted: () -> Unit = {}) {
        val currentState = _uiState.value
        val errors = validateProfileInput(currentState)
        if (errors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    fieldErrors = errors,
                    validationError = errors.values.first(),
                    successMessage = null
                )
            }
            return
        }

        if (currentState.isUploadingPhoto) {
            _uiState.update { it.copy(validationError = "Please wait for your profile photo to finish uploading.") }
            return
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                validationError = null,
                fieldErrors = emptyMap(),
                successMessage = null
            )
        }

        val cleanBrand = currentState.motorcycleBrand.trim()
        val cleanModel = currentState.motorcycleModel.trim()
        val combinedBike = "$cleanBrand $cleanModel".trim()
        val cleanRegNo = normalizeRegistrationNumber(currentState.motorcycleRegistrationNumber)
        val cleanPhone = normalizePhone(currentState.phoneNumber)
        val cleanStyles = deduplicateList(currentState.ridingStyles, normalizeStyles = true)
        val cleanDestinations = deduplicateList(currentState.preferredDestinations, normalizeStyles = false)
        val derivedStartCity = currentState.startingCity.trim()
            .ifBlank { currentState.cityState.split(",").firstOrNull()?.trim().orEmpty() }

        viewModelScope.launch {
            val dto = ProfileDto(
                fullName = currentState.fullName.trim(),
                email = currentState.email.trim().lowercase(),
                phoneNumber = cleanPhone,
                age = currentState.age.toIntOrNull(),
                cityState = currentState.cityState.trim(),
                bio = currentState.bio.trim().ifBlank { null },
                avatarUrl = currentState.avatarUrl?.takeIf { !it.startsWith("ic_avatar_") },
                themePreference = currentState.themePreference,

                ridingExperience = currentState.ridingExperience.trim(),
                yearsExperience = currentState.yearsExperience.toIntOrNull(),
                motorcycleBrand = cleanBrand,
                motorcycleModel = cleanModel,
                motorcycleBrandModel = combinedBike,
                motorcycleCc = currentState.motorcycleCc.toIntOrNull(),
                motorcycleRegistrationNumber = cleanRegNo,
                ridingStyles = cleanStyles.joinToString(", "),
                ridingStylesList = cleanStyles,
                preferredDestinations = cleanDestinations.joinToString(", "),
                preferredDestinationsList = cleanDestinations,
                typicalDistance = currentState.typicalDistance.trim().ifBlank { null },
                preferredGroupSize = currentState.preferredGroupSize.trim().ifBlank { null },
                isOpenToTeams = if (currentState.isOpenToNewTeams) 1 else 0,
                isWillingToMentor = if (currentState.isWillingToMentor) 1 else 0,

                minBudget = currentState.minBudget.toIntOrNull(),
                maxBudget = currentState.maxBudget.toIntOrNull(),
                preferredDuration = currentState.preferredDuration.trim().ifBlank { null },
                preferredDepartureTime = currentState.preferredDepartureTime.trim().ifBlank { null },
                travelPace = currentState.travelPace.trim().ifBlank { null },
                accommodationPreference = currentState.accommodationPreference.trim().ifBlank { null },
                startingCity = derivedStartCity.ifBlank { null },

                helmetGearConfirmed = if (currentState.helmetGearConfirmed) 1 else 0,
                emergencyContactName = currentState.emergencyContactName.trim().ifBlank { null },
                emergencyContactPhone = currentState.emergencyContactPhone.trim().ifBlank { null },
                preferredLanguage = currentState.preferredLanguage.trim().ifBlank { null },
                shareLiveLocation = if (currentState.shareLiveLocation) 1 else 0,
                agreeSafetyGuidelines = if (currentState.agreeSafetyGuidelines) 1 else 0
            )

            val result = repository.updateProfile(dto)
            result.fold(
                onSuccess = { savedDto ->
                    SessionManager.getInstanceOrNull()?.let { sm ->
                        sm.setProfileCompleted(savedDto.profileCompleted)
                        sm.updateUserSummary(savedDto.fullName, savedDto.email, savedDto.cityState)
                    }
                    _uiState.update { state ->
                        applyDtoToState(state, savedDto).copy(
                            isEditing = false,
                            isSaving = false,
                            fieldErrors = emptyMap(),
                            validationError = null,
                            successMessage = "Rider profile saved successfully ✓"
                        )
                    }
                    onCompleted()
                },
                onFailure = { error ->
                    val serverFieldErrors = (error as? ProfileValidationException)?.fieldErrors ?: emptyMap()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            fieldErrors = serverFieldErrors,
                            validationError = error.localizedMessage ?: "Failed to save profile. Please check your details."
                        )
                    }
                }
            )
        }
    }

    fun updateFullName(value: String) = _uiState.update {
        it.copy(fullName = value, validationError = null, fieldErrors = it.fieldErrors - FIELD_FULL_NAME)
    }

    fun updateEmail(value: String) = _uiState.update {
        it.copy(email = value, validationError = null, fieldErrors = it.fieldErrors - FIELD_EMAIL)
    }

    fun updatePhoneNumber(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(16)
        _uiState.update {
            it.copy(phoneNumber = filtered, validationError = null, fieldErrors = it.fieldErrors - FIELD_PHONE_NUMBER)
        }
    }

    fun updateAge(value: String) = _uiState.update {
        it.copy(age = value.filter { c -> c.isDigit() }.take(3))
    }

    fun updateCityState(value: String) = _uiState.update {
        it.copy(cityState = value, validationError = null, fieldErrors = it.fieldErrors - FIELD_CITY_STATE)
    }

    fun updateBio(value: String) = _uiState.update { it.copy(bio = value) }

    fun updateMotorcycleBrand(value: String) = _uiState.update {
        val combined = listOf(value.trim(), it.motorcycleModel.trim()).filter { s -> s.isNotEmpty() }.joinToString(" ")
        it.copy(
            motorcycleBrand = value,
            motorcycleBrandModel = combined,
            validationError = null,
            fieldErrors = it.fieldErrors - FIELD_MOTORCYCLE_BRAND
        )
    }

    fun updateMotorcycleModel(value: String) = _uiState.update {
        val combined = listOf(it.motorcycleBrand.trim(), value.trim()).filter { s -> s.isNotEmpty() }.joinToString(" ")
        it.copy(
            motorcycleModel = value,
            motorcycleBrandModel = combined,
            validationError = null,
            fieldErrors = it.fieldErrors - FIELD_MOTORCYCLE_MODEL
        )
    }

    fun updateMotorcycleBrandModel(value: String) {
        val (b, m) = splitBrandModel(null, null, value)
        _uiState.update {
            it.copy(
                motorcycleBrandModel = value,
                motorcycleBrand = b,
                motorcycleModel = m,
                validationError = null
            )
        }
    }

    fun updateMotorcycleCc(value: String) = _uiState.update {
        it.copy(
            motorcycleCc = value.filter { c -> c.isDigit() }.take(4),
            validationError = null,
            fieldErrors = it.fieldErrors - FIELD_MOTORCYCLE_CC
        )
    }

    fun updateMotorcycleRegistrationNumber(value: String) {
        val cleaned = value.uppercase().filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(16)
        _uiState.update {
            it.copy(
                motorcycleRegistrationNumber = cleaned,
                validationError = null,
                fieldErrors = it.fieldErrors - FIELD_MOTORCYCLE_REG
            )
        }
    }

    fun updateRidingExperience(value: String) = _uiState.update {
        it.copy(
            ridingExperience = value,
            validationError = null,
            fieldErrors = it.fieldErrors - FIELD_RIDING_EXPERIENCE
        )
    }

    fun updateYearsExperience(value: String) = _uiState.update {
        it.copy(
            yearsExperience = value.filter { c -> c.isDigit() }.take(2),
            validationError = null,
            fieldErrors = it.fieldErrors - FIELD_YEARS_EXPERIENCE
        )
    }

    fun toggleRidingStyle(style: String) {
        _uiState.update { state ->
            val current = state.ridingStyles.toMutableList()
            val existingIdx = current.indexOfFirst { it.equals(style, ignoreCase = true) }
            if (existingIdx >= 0) current.removeAt(existingIdx) else current.add(style)
            state.copy(
                ridingStyles = deduplicateList(current, normalizeStyles = true),
                validationError = null,
                fieldErrors = state.fieldErrors - FIELD_RIDING_STYLES
            )
        }
    }

    fun updateTypicalDistance(value: String) = _uiState.update { it.copy(typicalDistance = value) }

    fun toggleDestination(dest: String) {
        _uiState.update { state ->
            val current = state.preferredDestinations.toMutableList()
            val existingIdx = current.indexOfFirst { it.equals(dest, ignoreCase = true) }
            if (existingIdx >= 0) current.removeAt(existingIdx) else current.add(dest)
            state.copy(preferredDestinations = deduplicateList(current, normalizeStyles = false))
        }
    }

    fun updatePreferredGroupSize(value: String) = _uiState.update { it.copy(preferredGroupSize = value) }
    fun updateOpenToNewTeams(value: Boolean) = _uiState.update { it.copy(isOpenToNewTeams = value) }
    fun updateWillingToMentor(value: Boolean) = _uiState.update { it.copy(isWillingToMentor = value) }

    fun updateMinBudget(value: String) = _uiState.update {
        it.copy(minBudget = value.filter { c -> c.isDigit() }.take(6), fieldErrors = it.fieldErrors - FIELD_MAX_BUDGET)
    }

    fun updateMaxBudget(value: String) = _uiState.update {
        it.copy(maxBudget = value.filter { c -> c.isDigit() }.take(6), fieldErrors = it.fieldErrors - FIELD_MAX_BUDGET)
    }

    fun updatePreferredDuration(value: String) = _uiState.update { it.copy(preferredDuration = value) }
    fun updatePreferredDepartureTime(value: String) = _uiState.update { it.copy(preferredDepartureTime = value) }
    fun updateTravelPace(value: String) = _uiState.update { it.copy(travelPace = value) }
    fun updateAccommodationPreference(value: String) = _uiState.update { it.copy(accommodationPreference = value) }
    fun updateStartingCity(value: String) = _uiState.update { it.copy(startingCity = value) }

    fun updateHelmetGearConfirmed(value: Boolean) = _uiState.update { it.copy(helmetGearConfirmed = value) }
    fun updateEmergencyContactName(value: String) = _uiState.update { it.copy(emergencyContactName = value) }
    fun updateEmergencyContactPhone(value: String) = _uiState.update { it.copy(emergencyContactPhone = value) }
    fun updatePreferredLanguage(value: String) = _uiState.update { it.copy(preferredLanguage = value) }
    fun updateShareLiveLocation(value: Boolean) = _uiState.update { it.copy(shareLiveLocation = value) }
    fun updateAgreeSafetyGuidelines(value: Boolean) = _uiState.update { it.copy(agreeSafetyGuidelines = value) }

    fun updateThemePreference(theme: String) {
        _uiState.update { it.copy(themePreference = theme) }
        if (validateProfileInput(_uiState.value).isEmpty()) {
            saveProfile()
        }
    }

    companion object {
        const val FIELD_FULL_NAME = "full_name"
        const val FIELD_EMAIL = "email"
        const val FIELD_PHONE_NUMBER = "phone_number"
        const val FIELD_AVATAR_URL = "avatar_url"
        const val FIELD_CITY_STATE = "city_state"
        const val FIELD_MOTORCYCLE_BRAND = "motorcycle_brand"
        const val FIELD_MOTORCYCLE_MODEL = "motorcycle_model"
        const val FIELD_MOTORCYCLE_CC = "motorcycle_cc"
        const val FIELD_MOTORCYCLE_REG = "motorcycle_registration_number"
        const val FIELD_NUMBER_PLATE_PROOF = "number_plate_proof"
        const val FIELD_RIDING_EXPERIENCE = "riding_experience"
        const val FIELD_YEARS_EXPERIENCE = "years_experience"
        const val FIELD_RIDING_STYLES = "riding_styles"
        const val FIELD_MAX_BUDGET = "max_budget"

        val EXPERIENCE_LEVELS = listOf("Beginner", "Intermediate", "Experienced")
        val RIDING_STYLE_OPTIONS = listOf("Scenic", "Adventure", "Touring", "Weekend Rides", "Long Distance")
        val DESTINATION_OPTIONS = listOf("Ooty", "Coorg", "Munnar", "Goa", "Pondicherry", "Araku Valley", "Yelagiri", "Kodaikanal", "Ladakh", "Spiti Valley")
        val DURATION_OPTIONS = listOf("Day Ride", "Weekend (2-3 days)", "Extended (4-7 days)", "Expedition (7+ days)")

        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val REG_NO_REGEX = Regex("^(?=.*[A-Z])(?=.*\\d)[A-Z0-9]{6,15}$")

        fun normalizePhone(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
                digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
                else -> digits
            }
        }

        fun isValidPhone(raw: String): Boolean {
            val digits = normalizePhone(raw)
            if (digits.length !in 10..15) return false
            if (digits.all { it == digits[0] }) return false
            return true
        }

        fun normalizeRegistrationNumber(raw: String): String {
            return raw.trim().uppercase().replace(Regex("\\s+"), " ")
        }

        fun isValidRegistrationNumber(raw: String): Boolean {
            val compact = normalizeRegistrationNumber(raw).replace(Regex("[^A-Z0-9]"), "")
            return REG_NO_REGEX.matches(compact)
        }

        fun isRealUploadedAvatar(avatarUrl: String?, hasLocalPhotoUri: Boolean): Boolean {
            if (hasLocalPhotoUri) return true
            val trimmed = avatarUrl?.trim().orEmpty()
            return trimmed.isNotEmpty() && !trimmed.startsWith("ic_avatar_")
        }

        fun deduplicateList(items: List<String>, normalizeStyles: Boolean): List<String> {
            val seen = mutableSetOf<String>()
            val result = mutableListOf<String>()
            items.forEach { raw ->
                var item = raw.trim()
                if (item.isEmpty()) return@forEach
                if (normalizeStyles) {
                    item = when (item.lowercase()) {
                        "scenic" -> "Scenic"
                        "adventure" -> "Adventure"
                        "touring" -> "Touring"
                        "weekend rides", "weekend ride" -> "Weekend Rides"
                        "long distance", "highway" -> "Long Distance"
                        else -> item
                    }
                }
                if (seen.add(item.lowercase())) {
                    result.add(item)
                }
            }
            return result
        }

        fun splitBrandModel(brand: String?, model: String?, brandModel: String?): Pair<String, String> {
            var b = brand?.trim().orEmpty()
            var m = model?.trim().orEmpty()
            val bm = brandModel?.trim().orEmpty()
            if (b.isEmpty() && m.isEmpty() && bm.isNotEmpty()) {
                val multiBrands = listOf("Royal Enfield", "Harley-Davidson", "Harley Davidson", "Moto Guzzi", "CF Moto", "Hero MotoCorp")
                val matched = multiBrands.firstOrNull { bm.startsWith("$it ", ignoreCase = true) }
                if (matched != null) {
                    b = bm.substring(0, matched.length)
                    m = bm.substring(matched.length).trim()
                } else if (bm.contains(" ")) {
                    val idx = bm.indexOf(' ')
                    b = bm.substring(0, idx).trim()
                    m = bm.substring(idx + 1).trim()
                } else {
                    b = bm
                }
            }
            return b to m
        }

        fun validateMandatoryFields(state: ProfileState): Map<String, String> {
            val errors = linkedMapOf<String, String>()
            if (state.fullName.trim().length < 2) {
                errors[FIELD_FULL_NAME] = "Full Name is required."
            }
            if (!EMAIL_REGEX.matches(state.email.trim())) {
                errors[FIELD_EMAIL] = "Enter a valid Email Address."
            }
            if (!isValidPhone(state.phoneNumber)) {
                errors[FIELD_PHONE_NUMBER] = "Enter a valid 10-digit mobile number."
            }
            if (!isRealUploadedAvatar(state.avatarUrl, state.photoUri != null)) {
                errors[FIELD_AVATAR_URL] = "Upload a Profile Photo to continue."
            }
            if (state.cityState.trim().length < 2) {
                errors[FIELD_CITY_STATE] = "City and State are required."
            }
            if (state.motorcycleBrand.trim().isEmpty()) {
                errors[FIELD_MOTORCYCLE_BRAND] = "Motorcycle Brand is required."
            }
            if (state.motorcycleModel.trim().isEmpty()) {
                errors[FIELD_MOTORCYCLE_MODEL] = "Motorcycle Model is required."
            }
            val cc = state.motorcycleCc.toIntOrNull()
            if (cc == null || cc < 50 || cc > 2500) {
                errors[FIELD_MOTORCYCLE_CC] = "Enter valid Engine Capacity (50-2500 CC)."
            }
            if (EXPERIENCE_LEVELS.none { it.equals(state.ridingExperience.trim(), ignoreCase = true) }) {
                errors[FIELD_RIDING_EXPERIENCE] = "Select your Riding Experience Level."
            }
            val years = state.yearsExperience.toIntOrNull()
            if (years == null || years < 0 || years > 70) {
                errors[FIELD_YEARS_EXPERIENCE] = "Enter Years of Riding Experience (0-70)."
            }
            if (state.ridingStyles.isEmpty()) {
                errors[FIELD_RIDING_STYLES] = "Select at least one Preferred Riding Style."
            }
            return errors
        }

        fun validateProfileInput(state: ProfileState): Map<String, String> {
            val errors = validateMandatoryFields(state).toMutableMap()
            val minB = state.minBudget.toIntOrNull()
            val maxB = state.maxBudget.toIntOrNull()
            if (minB != null && maxB != null && maxB < minB) {
                errors[FIELD_MAX_BUDGET] = "Maximum budget cannot be less than minimum budget."
            }
            return errors
        }

        fun computeCompletionPercentage(state: ProfileState): Int {
            val missingCount = validateMandatoryFields(state).size
            val totalMandatory = 11
            val completed = (totalMandatory - missingCount).coerceIn(0, totalMandatory)
            return (completed * 100) / totalMandatory
        }
    }
}

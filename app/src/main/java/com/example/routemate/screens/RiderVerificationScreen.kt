package com.example.routemate.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.routemate.data.remote.AdminVerificationSubmissionDto
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.remote.VerificationDocumentDto
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.example.routemate.utils.OnDeviceFaceCheckHelper
import com.example.routemate.utils.VerificationFileUtils
import com.example.routemate.viewmodel.AttachmentSlotState
import com.example.routemate.viewmodel.AttachmentUploadStage
import com.example.routemate.viewmodel.VerificationSlot
import com.example.routemate.viewmodel.VerificationViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class PreviewModalTarget(
    val title: String,
    val imageUri: Uri? = null,
    val pdfBitmap: Bitmap? = null,
    val file: File? = null,
    val mimeType: String = "image/jpeg"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RiderVerificationScreen(
    onBack: () -> Unit,
    viewModel: VerificationViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode

    var fullName by remember { mutableStateOf("") }
    var licenseNumber by remember { mutableStateOf("") }
    var selectedDocType by remember { mutableStateOf("Driving Licence") }
    var consentGiven by remember { mutableStateOf(false) }
    var faceCheckStatus by remember { mutableStateOf("not_run") }
    var faceSimilarityScore by remember { mutableStateOf<Double?>(null) }
    var faceCheckSummary by remember { mutableStateOf<String?>(null) }

    var showSelfieSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var vehicleNumberInput by remember { mutableStateOf("") }
    var localErrorBanner by remember { mutableStateOf<String?>(null) }
    var previewTarget by remember { mutableStateOf<PreviewModalTarget?>(null) }

    LaunchedEffect(uiState.status.vehicleVerification?.vehicleNumber) {
        val existingPlate = uiState.status.vehicleVerification?.vehicleNumber
        if (vehicleNumberInput.isBlank() && !existingPlate.isNullOrBlank()) {
            vehicleNumberInput = existingPlate
        }
    }

    var rejectTargetSubmission by remember { mutableStateOf<AdminVerificationSubmissionDto?>(null) }
    var rejectReasonInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.loadStatus(showLoader = true, context = context)
    }

    LaunchedEffect(uiState.status.fullName, uiState.status.documentType) {
        if (fullName.isBlank()) {
            val prefill = uiState.status.fullName?.takeIf { it.isNotBlank() }
                ?: SessionManager.getInstanceOrNull()?.getUserName().orEmpty()
            if (prefill.isNotBlank()) {
                fullName = prefill
            }
        }
        if (!uiState.status.documentType.isNullOrBlank()) {
            selectedDocType = uiState.status.documentType ?: selectedDocType
        }
    }

    // 1. Storage Access Framework Pickers (PDF, JPG, JPEG, PNG, WEBP)
    val drivingLicencePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localErrorBanner = null
            viewModel.attachAndUploadFile(
                context = context,
                slot = VerificationSlot.DRIVING_LICENCE,
                sourceUri = uri,
                documentTypeLabel = selectedDocType
            )
        }
    }

    val motorcycleRcPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localErrorBanner = null
            viewModel.attachAndUploadFile(
                context = context,
                slot = VerificationSlot.MOTORCYCLE_RC,
                sourceUri = uri,
                documentTypeLabel = "Motorcycle RC"
            )
        }
    }

    // 2. Android Photo Picker for Gallery Images
    val idPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localErrorBanner = null
            viewModel.attachAdditionalIdPhotoOnly(context, uri)
        }
    }

    val selfieGalleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localErrorBanner = null
            viewModel.attachAndUploadFile(
                context = context,
                slot = VerificationSlot.SELFIE,
                sourceUri = uri,
                documentTypeLabel = "Selfie Photo"
            )
        }
    }

    // 3. Camera Capture via FileProvider + Runtime CAMERA Permission
    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            localErrorBanner = null
            viewModel.attachAndUploadFile(
                context = context,
                slot = VerificationSlot.SELFIE,
                sourceUri = captured,
                documentTypeLabel = "Selfie Photo"
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (_, uri) = VerificationFileUtils.createCameraCaptureTarget(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            localErrorBanner = "Camera permission is required to capture a live selfie. You can grant it or choose a photo from Gallery."
        }
    }

    fun launchCameraForSelfie() {
        localErrorBanner = null
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (_, uri) = VerificationFileUtils.createCameraCaptureTarget(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun openSlotPreview(title: String, slotState: AttachmentSlotState) {
        val file = slotState.preparedFile?.file
        when {
            slotState.isPdf -> {
                previewTarget = PreviewModalTarget(
                    title = title,
                    pdfBitmap = slotState.pdfThumbnail,
                    file = file,
                    mimeType = "application/pdf"
                )
            }
            slotState.localUri != null -> {
                previewTarget = PreviewModalTarget(
                    title = title,
                    imageUri = slotState.localUri,
                    file = file,
                    mimeType = slotState.mimeType ?: "image/jpeg"
                )
            }
            else -> {
                localErrorBanner = "Preview still loading from server. Tap Refresh in a moment."
            }
        }
    }

    val status = uiState.status.verificationStatus.lowercase()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Rider Verification",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (isDark) DarkTextPrimary else DeepNavy
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadStatus(showLoader = true, context = context) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = if (isDark) Cyan else OceanBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                )
            )
        },
        containerColor = if (isDark) DarkBackground else IceBlue
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (uiState.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (isDark) Cyan else OceanBlue
                )
            }

            // Status Banner
            when (status) {
                "approved" -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, AccentGreen)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AccentGreen),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Verified Rider", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AccentGreen)
                                Text(
                                    "Your identity and licence are authenticated. The verified badge appears on your profile and rides.",
                                    fontSize = 12.sp,
                                    color = if (isDark) DarkTextSecondary else DeepNavy
                                )
                                if (uiState.status.maskedLicense != null) {
                                    Text(
                                        "Licence: ${uiState.status.maskedLicense}",
                                        fontSize = 11.sp,
                                        color = AccentGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
                "pending" -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = AccentOrange.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, AccentOrange)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AccentOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Verification Pending Review", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AccentOrange)
                                Text(
                                    "Your documents have been securely uploaded and are awaiting administrator approval.",
                                    fontSize = 12.sp,
                                    color = if (isDark) DarkTextSecondary else DeepNavy
                                )
                                uiState.status.submittedAt?.let { submitted ->
                                    Text("Submitted: $submitted", fontSize = 11.sp, color = AccentOrange, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                "rejected" -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Verification Not Approved", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.error)
                                Text(
                                    uiState.status.rejectionReason ?: "Document details could not be authenticated.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "Please update or replace your documents and resubmit below.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                else -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                                Text("Get Verified Rider Badge", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (isDark) DarkTextPrimary else DeepNavy)
                            }
                            Text(
                                "RouteMate verifies riders to foster safe group touring. Verified riders get a blue checkmark badge on their profile, matching cards, and teams.",
                                fontSize = 12.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }

            // Success banner
            if (uiState.successMessage != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = AccentGreen.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AccentGreen, modifier = Modifier.size(18.dp))
                        Text(
                            uiState.successMessage ?: "",
                            color = AccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Combined screen-level or permission error banner
            val activeError = localErrorBanner ?: uiState.errorMessage
            if (activeError != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text(
                            activeError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Submitted documents summary when pending or approved (persists across reopens)
            if (status == "approved" || status == "pending") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Submitted Verification Documents",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )
                        listOf(
                            "Driving Licence Document" to uiState.drivingLicence,
                            "Motorcycle RC" to uiState.motorcycleRc,
                            "Selfie / Identity Photo" to uiState.selfie
                        ).forEach { (title, slotState) ->
                            if (slotState.isAttached) {
                                DocumentUploadRow(
                                    label = title,
                                    slotState = slotState,
                                    isEditable = false,
                                    isDark = isDark,
                                    onAttachClick = {},
                                    onPreviewClick = { openSlotPreview(title, slotState) },
                                    onRemoveClick = {},
                                    onRetryClick = {}
                                )
                            }
                        }
                    }
                }
            }

            // Submission Form (Shown if unverified or rejected)
            if (status != "approved" && status != "pending") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Submit Identity Documents",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy
                        )

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Legal Name (as on Driving Licence)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "Document Type",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) DarkTextSecondary else DeepNavy
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("Driving Licence", "Motorcycle RC", "Govt ID").forEach { dt ->
                                FilterChip(
                                    selected = selectedDocType == dt,
                                    onClick = { selectedDocType = dt },
                                    label = { Text(dt, fontSize = 11.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = licenseNumber,
                            onValueChange = { licenseNumber = it },
                            label = { Text("Licence / Registration Number (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "Accepted formats: PDF, JPG, JPEG, PNG, WEBP (max 8 MB per file)",
                            fontSize = 11.sp,
                            color = if (isDark) DarkTextSecondary else Color.Gray
                        )

                        // 1. Driving Licence Document
                        DocumentUploadRow(
                            label = "Driving Licence Document *",
                            slotState = uiState.drivingLicence,
                            isEditable = !uiState.isSubmitting,
                            isDark = isDark,
                            onAttachClick = {
                                drivingLicencePicker.launch(
                                    arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                                )
                            },
                            onPreviewClick = {
                                openSlotPreview("Driving Licence Document", uiState.drivingLicence)
                            },
                            onRemoveClick = {
                                viewModel.removeAttachment(VerificationSlot.DRIVING_LICENCE)
                            },
                            onRetryClick = {
                                viewModel.retrySlotUpload(VerificationSlot.DRIVING_LICENCE, selectedDocType)
                            }
                        )

                        // 2. Motorcycle RC (Optional)
                        DocumentUploadRow(
                            label = "Motorcycle RC (Optional)",
                            slotState = uiState.motorcycleRc,
                            isEditable = !uiState.isSubmitting,
                            isDark = isDark,
                            onAttachClick = {
                                motorcycleRcPicker.launch(
                                    arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                                )
                            },
                            onPreviewClick = {
                                openSlotPreview("Motorcycle RC", uiState.motorcycleRc)
                            },
                            onRemoveClick = {
                                viewModel.removeAttachment(VerificationSlot.MOTORCYCLE_RC)
                            },
                            onRetryClick = {
                                viewModel.retrySlotUpload(VerificationSlot.MOTORCYCLE_RC, "Motorcycle RC")
                            }
                        )

                        // 3. Selfie / Identity Photo (Camera or Gallery)
                        DocumentUploadRow(
                            label = "Selfie / Identity Photo *",
                            slotState = uiState.selfie,
                            isEditable = !uiState.isSubmitting,
                            isDark = isDark,
                            onAttachClick = { showSelfieSourceDialog = true },
                            onPreviewClick = {
                                openSlotPreview("Selfie / Identity Photo", uiState.selfie)
                            },
                            onRemoveClick = {
                                viewModel.removeAttachment(VerificationSlot.SELFIE)
                            },
                            onRetryClick = {
                                viewModel.retrySlotUpload(VerificationSlot.SELFIE, "Selfie Photo")
                            }
                        )

                        // Functional Pick ID Photo & Pick Selfie Photo buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    idPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !uiState.isSubmitting,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (uiState.idPhotoUri != null) Icons.Default.CheckCircle else Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = if (uiState.idPhotoUri != null) AccentGreen else (if (isDark) Cyan else OceanBlue),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.idPhotoUri != null) "ID Photo Ready ✓" else "Pick ID Photo",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { showSelfieSourceDialog = true },
                                enabled = !uiState.isSubmitting,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (uiState.selfiePhotoUri != null) Icons.Default.CheckCircle else Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = if (uiState.selfiePhotoUri != null) AccentGreen else (if (isDark) Cyan else OceanBlue),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.selfiePhotoUri != null) "Selfie Ready ✓" else "Pick Selfie Photo",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact Photo Previews row for ID Photo + Selfie Photo
                        if (uiState.idPhotoUri != null || uiState.selfiePhotoUri != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                uiState.idPhotoUri?.let { idUri ->
                                    PhotoThumbnailPreviewCard(
                                        title = "ID Photo Preview",
                                        uri = idUri,
                                        isDark = isDark,
                                        onClick = {
                                            previewTarget = PreviewModalTarget(
                                                title = "ID Photo",
                                                imageUri = idUri
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                uiState.selfiePhotoUri?.let { selfieUri ->
                                    PhotoThumbnailPreviewCard(
                                        title = "Selfie Preview",
                                        uri = selfieUri,
                                        isDark = isDark,
                                        onClick = {
                                            previewTarget = PreviewModalTarget(
                                                title = "Selfie Photo",
                                                imageUri = selfieUri
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = consentGiven,
                                onCheckedChange = { consentGiven = it }
                            )
                            Text(
                                text = "I consent to optional on-device selfie-to-ID pre-check for verification assistance (final approval remains with admin).",
                                fontSize = 11.sp,
                                color = if (isDark) DarkTextSecondary else Color.DarkGray
                            )
                        }

                        if (consentGiven && uiState.idPhotoUri != null && uiState.selfiePhotoUri != null) {
                            OutlinedButton(
                                onClick = {
                                    val res = OnDeviceFaceCheckHelper.compareSelfieAndId(
                                        context,
                                        uiState.idPhotoUri,
                                        uiState.selfiePhotoUri
                                    )
                                    faceCheckStatus = res.status
                                    faceSimilarityScore = res.similarityScore
                                    faceCheckSummary = res.summary
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Run On-Device Face Pre-Check", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        faceCheckSummary?.let { summaryText ->
                            Surface(
                                color = if (isDark) DarkSurfaceVariant else IceBlue,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = summaryText,
                                    fontSize = 11.sp,
                                    color = if (isDark) Cyan else OceanBlue,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                localErrorBanner = null
                                viewModel.submitVerification(
                                    fullName = fullName,
                                    documentType = selectedDocType,
                                    licenseNumber = licenseNumber.ifBlank { null },
                                    faceCheckStatus = faceCheckStatus,
                                    faceSimilarityScore = faceSimilarityScore,
                                    consentGiven = consentGiven
                                )
                            },
                            enabled = !uiState.isSubmitting &&
                                uiState.drivingLicence.stage != AttachmentUploadStage.UPLOADING &&
                                uiState.motorcycleRc.stage != AttachmentUploadStage.UPLOADING &&
                                uiState.selfie.stage != AttachmentUploadStage.UPLOADING,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) Cyan else OceanBlue,
                                contentColor = if (isDark) DeepNavy else Color.White
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (uiState.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = if (isDark) DeepNavy else Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Uploading & Submitting...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Submit for Administrator Verification", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Administrator Review Queue (Rendered only for admin accounts)
            if (uiState.status.isAdmin) {
                AdminVerificationReviewSection(
                    submissions = uiState.adminSubmissions,
                    isLoading = uiState.isLoadingAdmin,
                    actionId = uiState.adminActionId,
                    adminMessage = uiState.adminMessage,
                    downloadedFiles = uiState.downloadedAdminDocs,
                    isDark = isDark,
                    onRefresh = { viewModel.loadAdminQueue(context = context) },
                    onPreviewDoc = { label, doc ->
                        val cachedFile = uiState.downloadedAdminDocs[doc.id]
                        if (cachedFile != null && cachedFile.exists()) {
                            if (doc.mimeType.equals("application/pdf", ignoreCase = true)) {
                                previewTarget = PreviewModalTarget(
                                    title = label,
                                    file = cachedFile,
                                    mimeType = "application/pdf"
                                )
                            } else {
                                previewTarget = PreviewModalTarget(
                                    title = label,
                                    imageUri = Uri.fromFile(cachedFile),
                                    file = cachedFile,
                                    mimeType = doc.mimeType
                                )
                            }
                        } else {
                            viewModel.prefetchAdminDoc(context, doc)
                            localErrorBanner = "Downloading document for preview..."
                        }
                    },
                    onApprove = { sub -> viewModel.approveAdminSubmission(sub.id, context = context) },
                    onReject = { sub ->
                        rejectReasonInput = ""
                        rejectTargetSubmission = sub
                    }
                )
            }

            // Security and Privacy Notice
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurfaceVariant else IceBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = if (isDark) Cyan else OceanBlue, modifier = Modifier.size(18.dp))
                    Text(
                        "Your verification documents are securely stored and never exposed to other riders. Full licence numbers are masked for your safety.",
                        fontSize = 11.sp,
                        color = if (isDark) DarkTextSecondary else DeepNavy,
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }

    // Camera or Gallery chooser dialog for Selfie / Identity Photo
    if (showSelfieSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSelfieSourceDialog = false },
            title = {
                Text(
                    "Selfie / Identity Photo",
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) DarkTextPrimary else DeepNavy
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose how you want to add your selfie photo:",
                        fontSize = 13.sp,
                        color = if (isDark) DarkTextSecondary else Color.DarkGray
                    )
                    Button(
                        onClick = {
                            showSelfieSourceDialog = false
                            launchCameraForSelfie()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Cyan else OceanBlue,
                            contentColor = if (isDark) DeepNavy else Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Take Photo with Camera", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showSelfieSourceDialog = false
                            selfieGalleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose from Gallery / Photos", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSelfieSourceDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Document / Photo Full-Screen Preview Modal
    previewTarget?.let { target ->
        var renderedPdf by remember(target) { mutableStateOf(target.pdfBitmap) }
        LaunchedEffect(target) {
            if (target.mimeType == "application/pdf" && renderedPdf == null && target.file != null) {
                renderedPdf = withContext(Dispatchers.IO) {
                    VerificationFileUtils.renderPdfFirstPage(target.file, targetWidthPx = 1100)
                }
            }
        }
        Dialog(onDismissRequest = { previewTarget = null }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            target.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { previewTarget = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 420.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDark) DarkBackground else IceBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            target.mimeType == "application/pdf" && renderedPdf != null -> {
                                Image(
                                    bitmap = renderedPdf!!.asImageBitmap(),
                                    contentDescription = target.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            target.imageUri != null -> {
                                Image(
                                    painter = rememberAsyncImagePainter(target.imageUri),
                                    contentDescription = target.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isDark) Cyan else OceanBlue,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        "PDF preview ready via external viewer",
                                        fontSize = 12.sp,
                                        color = if (isDark) DarkTextSecondary else Color.Gray
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (target.file != null) {
                            OutlinedButton(
                                onClick = {
                                    val opened = VerificationFileUtils.openFileWithExternalViewer(
                                        context = context,
                                        file = target.file,
                                        mimeType = target.mimeType
                                    )
                                    if (!opened) {
                                        localErrorBanner = "No external app found to open this file type."
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Externally", fontSize = 12.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Button(onClick = { previewTarget = null }, shape = RoundedCornerShape(10.dp)) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }

    // Admin rejection reason dialog
    rejectTargetSubmission?.let { sub ->
        AlertDialog(
            onDismissRequest = { rejectTargetSubmission = null },
            title = { Text("Reject Verification #${sub.id}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide a clear reason for ${sub.fullName}:", fontSize = 12.sp)
                    OutlinedTextField(
                        value = rejectReasonInput,
                        onValueChange = { rejectReasonInput = it },
                        label = { Text("Rejection reason") },
                        placeholder = { Text("e.g. Driving Licence image is blurry") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = rejectReasonInput.trim()
                        rejectTargetSubmission = null
                        viewModel.rejectAdminSubmission(sub.id, reason, context = context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Reject", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTargetSubmission = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun DocumentUploadRow(
    label: String,
    slotState: AttachmentSlotState,
    isEditable: Boolean,
    isDark: Boolean,
    onAttachClick: () -> Unit,
    onPreviewClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onRetryClick: () -> Unit
) {
    val borderColor = when (slotState.stage) {
        AttachmentUploadStage.UPLOADED -> AccentGreen
        AttachmentUploadStage.FAILED -> MaterialTheme.colorScheme.error
        AttachmentUploadStage.UPLOADING, AttachmentUploadStage.PREPARING -> if (isDark) Cyan else OceanBlue
        AttachmentUploadStage.EMPTY -> if (isDark) DarkBorder else Color.LightGray
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top aligned row: icon + label on left, button on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = when {
                        slotState.stage == AttachmentUploadStage.UPLOADED -> Icons.Default.CheckCircle
                        slotState.stage == AttachmentUploadStage.FAILED -> Icons.Default.ErrorOutline
                        slotState.isPdf -> Icons.Default.PictureAsPdf
                        slotState.isImage -> Icons.Default.Image
                        else -> Icons.Default.AttachFile
                    },
                    contentDescription = null,
                    tint = when {
                        slotState.stage == AttachmentUploadStage.UPLOADED -> AccentGreen
                        slotState.stage == AttachmentUploadStage.FAILED -> MaterialTheme.colorScheme.error
                        slotState.isAttached -> if (isDark) Cyan else OceanBlue
                        else -> if (isDark) DarkTextSecondary else Color.Gray
                    },
                    modifier = Modifier.size(20.dp)
                )

                Text(
                    text = label,
                    fontSize = 13.sp,
                    color = if (isDark) DarkTextPrimary else DeepNavy,
                    fontWeight = if (slotState.isAttached) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isEditable) {
                    TextButton(
                        onClick = onAttachClick,
                        enabled = slotState.stage != AttachmentUploadStage.UPLOADING &&
                            slotState.stage != AttachmentUploadStage.PREPARING,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 84.dp)
                    ) {
                        Text(
                            text = if (slotState.isAttached) "Replace" else "Attach File",
                            color = if (slotState.stage == AttachmentUploadStage.UPLOADED) AccentGreen else (if (isDark) Cyan else OceanBlue),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else if (slotState.stage == AttachmentUploadStage.UPLOADED) {
                    Surface(
                        color = AccentGreen.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (slotState.serverStatus == "approved") "Approved ✓" else "Uploaded ✓",
                            color = AccentGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Progress indicator while preparing/uploading
            if (slotState.stage == AttachmentUploadStage.PREPARING || slotState.stage == AttachmentUploadStage.UPLOADING) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { slotState.progress.coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (isDark) Cyan else OceanBlue
                    )
                    Text(
                        text = if (slotState.stage == AttachmentUploadStage.PREPARING) {
                            "Preparing file..."
                        } else {
                            "Uploading ${slotState.displayName ?: ""} (${(slotState.progress * 100).toInt()}%)..."
                        },
                        fontSize = 11.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray
                    )
                }
            }

            // Filename + status + preview row below attachment field
            if (slotState.displayName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isDark) DarkBackground else IceBlue)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (slotState.isImage && slotState.localUri != null) {
                        Image(
                            painter = rememberAsyncImagePainter(slotState.localUri),
                            contentDescription = slotState.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPreviewClick() }
                        )
                    } else if (slotState.isPdf && slotState.pdfThumbnail != null) {
                        Image(
                            bitmap = slotState.pdfThumbnail.asImageBitmap(),
                            contentDescription = slotState.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPreviewClick() }
                        )
                    } else {
                        Icon(
                            imageVector = if (slotState.isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                            contentDescription = null,
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slotState.displayName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) DarkTextPrimary else DeepNavy,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sizeText = if (slotState.fileSizeBytes > 0) {
                            VerificationFileUtils.formatFileSize(slotState.fileSizeBytes)
                        } else {
                            ""
                        }
                        val statusText = when (slotState.stage) {
                            AttachmentUploadStage.UPLOADED -> {
                                val labelSuffix = when (slotState.serverStatus) {
                                    "pending" -> "Pending verification ✓"
                                    "approved" -> "Verified ✓"
                                    else -> "Uploaded ✓"
                                }
                                listOf(sizeText, labelSuffix).filter { it.isNotBlank() }.joinToString(" • ")
                            }
                            AttachmentUploadStage.FAILED -> slotState.errorMessage ?: "Upload failed"
                            AttachmentUploadStage.UPLOADING -> listOf(sizeText, "Uploading...").filter { it.isNotBlank() }.joinToString(" • ")
                            else -> sizeText
                        }
                        if (statusText.isNotBlank()) {
                            Text(
                                text = statusText,
                                fontSize = 11.sp,
                                color = when (slotState.stage) {
                                    AttachmentUploadStage.UPLOADED -> AccentGreen
                                    AttachmentUploadStage.FAILED -> MaterialTheme.colorScheme.error
                                    else -> if (isDark) DarkTextSecondary else Color.Gray
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(onClick = onPreviewClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = "Preview",
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (slotState.stage == AttachmentUploadStage.FAILED && isEditable) {
                        TextButton(
                            onClick = onRetryClick,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentOrange)
                        }
                    }

                    if (isEditable && slotState.stage != AttachmentUploadStage.UPLOADING) {
                        IconButton(onClick = onRemoveClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Remove attachment",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else if (slotState.errorMessage != null) {
                Text(
                    text = slotState.errorMessage,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PhotoThumbnailPreviewCard(
    title: String,
    uri: Uri,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AccentGreen.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Image(
                painter = rememberAsyncImagePainter(uri),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) DarkTextPrimary else DeepNavy,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminVerificationReviewSection(
    submissions: List<AdminVerificationSubmissionDto>,
    isLoading: Boolean,
    actionId: Int?,
    adminMessage: String?,
    downloadedFiles: Map<Int, File>,
    isDark: Boolean,
    onRefresh: () -> Unit,
    onPreviewDoc: (String, VerificationDocumentDto) -> Unit,
    onApprove: (AdminVerificationSubmissionDto) -> Unit,
    onReject: (AdminVerificationSubmissionDto) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isDark) Cyan.copy(alpha = 0.5f) else OceanBlue.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                    Text(
                        "Administrator Review (${submissions.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isDark) DarkTextPrimary else DeepNavy
                    )
                }
                TextButton(onClick = onRefresh) { Text("Refresh", fontSize = 12.sp) }
            }

            if (adminMessage != null) {
                Text(adminMessage, color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (submissions.isEmpty()) {
                Text(
                    "No pending rider verifications awaiting review.",
                    fontSize = 12.sp,
                    color = if (isDark) DarkTextSecondary else Color.Gray
                )
            } else {
                submissions.forEach { sub ->
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${sub.fullName} (#${sub.userId})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isDark) DarkTextPrimary else DeepNavy
                            )
                            Text(
                                "${sub.documentType}${sub.maskedLicense?.let { " • $it" } ?: ""} • ${sub.email}",
                                fontSize = 11.sp,
                                color = if (isDark) DarkTextSecondary else Color.Gray
                            )
                            if (sub.documents.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    sub.documents.forEach { doc ->
                                        val isCached = downloadedFiles.containsKey(doc.id)
                                        OutlinedButton(
                                            onClick = { onPreviewDoc("${sub.fullName} - ${doc.documentType}", doc) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (doc.mimeType.equals("application/pdf", true)) Icons.Default.PictureAsPdf else Icons.Default.Visibility,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isCached) doc.documentType else "Load ${doc.documentType}",
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onApprove(sub) },
                                    enabled = actionId != sub.id,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Approve", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onReject(sub) },
                                    enabled = actionId != sub.id,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reject", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

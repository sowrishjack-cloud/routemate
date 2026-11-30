package com.example.routemate.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.example.routemate.viewmodel.ProfileViewModel

private val OnboardingDeepNavy: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkTextPrimary else Color(0xFF101D40)
private val OnboardingOceanBlue: Color @Composable get() = if (AppSettingsState.isDarkMode) Cyan else Color(0xFF1764C0)
private val OnboardingCyan = Color(0xFF42D9F5)
private val OnboardingIceBlue: Color @Composable get() = if (AppSettingsState.isDarkMode) DarkBackground else Color(0xFFEDF5FF)
private val OnboardingAccentGreen = Color(0xFF168568)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateProfileScreen(
    viewModel: ProfileViewModel = viewModel(),
    isFirstTimeFlow: Boolean = true,
    onProfileCompleted: () -> Unit = {},
    onPreviewHomeLimited: (() -> Unit)? = null,
    onLogoutClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val isDark = AppSettingsState.isDarkMode
    val sessionManager = remember { SessionManager.getInstance(context) }

    LaunchedEffect(Unit) {
        viewModel.loadProfileFromBackend()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoSelected(context, uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            viewModel.onCameraBitmapCaptured(bitmap)
        }
    }

    val resolvedAvatarUrl = remember(state.avatarUrl) {
        RetrofitClient.resolveMediaUrl(state.avatarUrl)
    }

    Scaffold(
        containerColor = OnboardingIceBlue,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OnboardingIceBlue)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Gradient Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF071A3C), Color(0xFF124D91), Color(0xFF20A6C9))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MANDATORY RIDER SETUP",
                                color = OnboardingCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Create Your Rider Profile",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (isFirstTimeFlow) {
                            OutlinedButton(
                                onClick = {
                                    sessionManager.clearSession()
                                    onLogoutClick()
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign Out",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Sign Out", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else if (onPreviewHomeLimited != null) {
                            TextButton(onClick = onPreviewHomeLimited) {
                                Text("Back", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text(
                        text = "Enter your real motorcycle, contact, and riding experience details. You need a complete profile to match with riders, join teams, or create rides.",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Profile Completion",
                            color = OnboardingCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text(
                                text = "${state.completionPercentage}% Complete",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { state.completionPercentage / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = OnboardingCyan,
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = OnboardingCyan
                )
            }

            // Profile Photo Card (Required)
            OnboardingSectionCard(
                title = "Profile Photo *",
                subtitle = "Required so fellow riders recognize you on rides",
                isDark = isDark
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val photoError = state.fieldErrors[ProfileViewModel.FIELD_AVATAR_URL]
                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .clip(CircleShape)
                            .border(
                                3.dp,
                                if (photoError != null) MaterialTheme.colorScheme.error else OnboardingCyan,
                                CircleShape
                            )
                            .background(if (isDark) DarkSurfaceVariant else Color(0xFFE3EEFC)),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            state.photoUri != null -> Image(
                                painter = rememberAsyncImagePainter(state.photoUri),
                                contentDescription = "Selected Profile Photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            !resolvedAvatarUrl.isNullOrBlank() -> Image(
                                painter = rememberAsyncImagePainter(resolvedAvatarUrl),
                                contentDescription = "Uploaded Profile Photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = "Add Photo",
                                    tint = OnboardingOceanBlue,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text("No Photo", fontSize = 10.sp, color = OnboardingOceanBlue, fontWeight = FontWeight.Medium)
                            }
                        }

                        if (state.isUploadingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = OnboardingCyan,
                                    strokeWidth = 3.dp
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !state.isUploadingPhoto && !state.isSaving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { cameraLauncher.launch(null) },
                            enabled = !state.isUploadingPhoto && !state.isSaving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (photoError != null) {
                        Text(
                            text = photoError,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else if (state.hasRealAvatar) {
                        Text(
                            text = "Profile photo ready ✓",
                            color = OnboardingAccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Section 1: Personal Information (Required)
            OnboardingSectionCard(
                title = "Personal Information",
                subtitle = "Fields marked * are mandatory and verified for uniqueness",
                isDark = isDark
            ) {
                ValidatedInputField(
                    label = "Full Name *",
                    value = state.fullName,
                    placeholder = "Enter your full name",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_FULL_NAME],
                    capitalization = KeyboardCapitalization.Words,
                    onValueChange = { viewModel.updateFullName(it) }
                )
                ValidatedInputField(
                    label = "Email Address *",
                    value = state.email,
                    placeholder = "you@example.com",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_EMAIL],
                    keyboardType = KeyboardType.Email,
                    onValueChange = { viewModel.updateEmail(it) }
                )
                ValidatedInputField(
                    label = "Phone Number *",
                    value = state.phoneNumber,
                    placeholder = "10-digit mobile number",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_PHONE_NUMBER],
                    keyboardType = KeyboardType.Phone,
                    onValueChange = { viewModel.updatePhoneNumber(it) }
                )
                ValidatedInputField(
                    label = "City & State *",
                    value = state.cityState,
                    placeholder = "e.g. Bengaluru, Karnataka",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_CITY_STATE],
                    capitalization = KeyboardCapitalization.Words,
                    onValueChange = { viewModel.updateCityState(it) }
                )
            }

            // Section 2: Motorcycle Information (Required)
            OnboardingSectionCard(
                title = "Motorcycle Information",
                subtitle = "Enter the actual bike you ride",
                isDark = isDark
            ) {
                ValidatedInputField(
                    label = "Motorcycle Brand *",
                    value = state.motorcycleBrand,
                    placeholder = "e.g. Royal Enfield, KTM, Yamaha",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_MOTORCYCLE_BRAND],
                    capitalization = KeyboardCapitalization.Words,
                    onValueChange = { viewModel.updateMotorcycleBrand(it) }
                )
                ValidatedInputField(
                    label = "Motorcycle Model *",
                    value = state.motorcycleModel,
                    placeholder = "e.g. Himalayan 450, Adventure 390",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_MOTORCYCLE_MODEL],
                    capitalization = KeyboardCapitalization.Words,
                    onValueChange = { viewModel.updateMotorcycleModel(it) }
                )
                ValidatedInputField(
                    label = "Engine Capacity (CC) *",
                    value = state.motorcycleCc,
                    placeholder = "e.g. 452",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_MOTORCYCLE_CC],
                    keyboardType = KeyboardType.Number,
                    onValueChange = { viewModel.updateMotorcycleCc(it) }
                )
                ValidatedInputField(
                    label = "Motorcycle Registration Number *",
                    value = state.motorcycleRegistrationNumber,
                    placeholder = "e.g. TN 01 AB 1234",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_MOTORCYCLE_REG],
                    capitalization = KeyboardCapitalization.Characters,
                    onValueChange = { viewModel.updateMotorcycleRegistrationNumber(it) }
                )
            }

            // Section 3: Riding Experience (Required)
            OnboardingSectionCard(
                title = "Riding Experience",
                subtitle = "No preselected values — choose your own",
                isDark = isDark
            ) {
                Text(
                    "Riding Experience Level *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = OnboardingDeepNavy
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProfileViewModel.EXPERIENCE_LEVELS.forEach { level ->
                        val isSelected = state.ridingExperience.equals(level, ignoreCase = true)
                        Surface(
                            onClick = { viewModel.updateRidingExperience(level) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                (if (isDark) OnboardingCyan else OnboardingOceanBlue).copy(alpha = 0.16f)
                            } else {
                                if (isDark) DarkSurfaceVariant else Color(0xFFF5F8FC)
                            },
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    isSelected -> if (isDark) OnboardingCyan else OnboardingOceanBlue
                                    state.fieldErrors.containsKey(ProfileViewModel.FIELD_RIDING_EXPERIENCE) -> MaterialTheme.colorScheme.error
                                    isDark -> DarkBorder
                                    else -> Color(0xFFD6E2F2)
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = level,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) OnboardingOceanBlue else OnboardingDeepNavy,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
                state.fieldErrors[ProfileViewModel.FIELD_RIDING_EXPERIENCE]?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }

                ValidatedInputField(
                    label = "Years of Riding Experience *",
                    value = state.yearsExperience,
                    placeholder = "e.g. 3",
                    errorText = state.fieldErrors[ProfileViewModel.FIELD_YEARS_EXPERIENCE],
                    keyboardType = KeyboardType.Number,
                    onValueChange = { viewModel.updateYearsExperience(it) }
                )

                Text(
                    "Preferred Riding Style * (Select one or more)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = OnboardingDeepNavy
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileViewModel.RIDING_STYLE_OPTIONS.forEach { style ->
                        val isSelected = state.ridingStyles.any { it.equals(style, ignoreCase = true) }
                        SelectableOptionChip(
                            label = style,
                            isSelected = isSelected,
                            isError = state.fieldErrors.containsKey(ProfileViewModel.FIELD_RIDING_STYLES),
                            isDark = isDark,
                            onClick = { viewModel.toggleRidingStyle(style) }
                        )
                    }
                }
                state.fieldErrors[ProfileViewModel.FIELD_RIDING_STYLES]?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }

            // Section 4: Travel Preferences (Optional)
            OnboardingSectionCard(
                title = "Travel Preferences (Optional)",
                subtitle = "Optional — leave blank or customize anytime",
                isDark = isDark
            ) {
                Text(
                    "Preferred Destinations",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = OnboardingDeepNavy
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileViewModel.DESTINATION_OPTIONS.forEach { dest ->
                        val isSelected = state.preferredDestinations.any { it.equals(dest, ignoreCase = true) }
                        SelectableOptionChip(
                            label = dest,
                            isSelected = isSelected,
                            isError = false,
                            isDark = isDark,
                            onClick = { viewModel.toggleDestination(dest) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ValidatedInputField(
                            label = "Min Budget (₹)",
                            value = state.minBudget,
                            placeholder = "Optional",
                            errorText = null,
                            keyboardType = KeyboardType.Number,
                            onValueChange = { viewModel.updateMinBudget(it) }
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        ValidatedInputField(
                            label = "Max Budget (₹)",
                            value = state.maxBudget,
                            placeholder = "Optional",
                            errorText = state.fieldErrors[ProfileViewModel.FIELD_MAX_BUDGET],
                            keyboardType = KeyboardType.Number,
                            onValueChange = { viewModel.updateMaxBudget(it) }
                        )
                    }
                }

                Text(
                    "Preferred Trip Duration (Optional)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = OnboardingDeepNavy
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ProfileViewModel.DURATION_OPTIONS.forEach { dur ->
                        val isSelected = state.preferredDuration.equals(dur, ignoreCase = true)
                        SelectableOptionChip(
                            label = dur,
                            isSelected = isSelected,
                            isError = false,
                            isDark = isDark,
                            onClick = {
                                viewModel.updatePreferredDuration(if (isSelected) "" else dur)
                            }
                        )
                    }
                }
            }

            if (state.validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = state.validationError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (state.successMessage != null) {
                Surface(
                    color = OnboardingAccentGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnboardingAccentGreen)
                        Text(
                            text = state.successMessage!!,
                            color = OnboardingAccentGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Button(
                onClick = { viewModel.saveProfile(onCompleted = onProfileCompleted) },
                enabled = !state.isSaving && !state.isUploadingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDark) OnboardingCyan else OnboardingOceanBlue,
                    contentColor = if (isDark) Color(0xFF071A3C) else Color.White
                )
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = if (isDark) Color(0xFF071A3C) else Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving Profile...", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save & Continue", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            if (isFirstTimeFlow && onPreviewHomeLimited != null) {
                TextButton(
                    onClick = onPreviewHomeLimited,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        "Explore Home & Learn first (Matching & Teams stay locked)",
                        fontSize = 12.sp,
                        color = if (isDark) DarkTextSecondary else Color.Gray,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun OnboardingSectionCard(
    title: String,
    subtitle: String? = null,
    isDark: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (isDark) DarkSurface else Color.White),
        border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = OnboardingDeepNavy)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, fontSize = 12.sp, color = if (isDark) DarkTextSecondary else Color.Gray)
                }
            }
            HorizontalDivider(color = if (isDark) DarkBorder else Color(0xFFEEF3FA))
            content()
        }
    }
}

@Composable
private fun ValidatedInputField(
    label: String,
    value: String,
    placeholder: String,
    errorText: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        isError = errorText != null,
        supportingText = errorText?.let { err -> { Text(err) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun SelectableOptionChip(
    label: String,
    isSelected: Boolean,
    isError: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            (if (isDark) OnboardingCyan else OnboardingOceanBlue).copy(alpha = 0.14f)
        } else {
            if (isDark) DarkSurfaceVariant else Color(0xFFF5F8FC)
        },
        border = BorderStroke(
            1.dp,
            when {
                isSelected -> if (isDark) OnboardingCyan else OnboardingOceanBlue
                isError -> MaterialTheme.colorScheme.error
                isDark -> DarkBorder
                else -> Color(0xFFD6E2F2)
            }
        ),
        modifier = Modifier.height(36.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            if (isSelected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    tint = if (isDark) OnboardingCyan else OnboardingOceanBlue,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) OnboardingOceanBlue else (if (isDark) DarkTextSecondary else Color(0xFF101D40)),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

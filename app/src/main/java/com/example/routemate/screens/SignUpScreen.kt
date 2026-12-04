package com.example.routemate.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routemate.R
import com.example.routemate.components.ServerConfigDialog
import com.example.routemate.data.repository.AuthRepository
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun SignUpScreen(
    onSignUpSuccess: () -> Unit,
    onSignInClick: () -> Unit
) {
    val context = LocalContext.current
    val isDark = AppSettingsState.isDarkMode
    val scope = rememberCoroutineScope()
    val sessionManager = remember { SessionManager.getInstance(context) }
    val authRepository = remember { AuthRepository(sessionManager) }

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var termsAccepted by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var showServerConfig by remember { mutableStateOf(false) }

    // Firebase Email Verification step state
    var isOtpStep by remember { mutableStateOf(false) }
    var pendingOtpEmail by remember { mutableStateOf("") }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(isOtpStep, resendCooldownSec) {
        if (isOtpStep && resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    // Automatically refresh Firebase user verification status when returning from Gmail app
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isOtpStep) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && isOtpStep && !isLoading) {
                scope.launch {
                    try {
                        val fbUser = FirebaseAuth.getInstance().currentUser ?: return@launch
                        fbUser.reload().await()
                        if (fbUser.isEmailVerified) {
                            successMessage = "Gmail verified! Tap 'I Have Verified My Gmail' or wait to finish registration."
                            errorMessage = null
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bgGradient = if (isDark) {
        listOf(Color(0xFF071120), DarkBackground, Color(0xFF0B192E))
    } else {
        listOf(Color(0xFFD8EBFC), IceBlue, Color.White)
    }

    val primaryTextColor = if (isDark) DarkTextPrimary else DeepNavy
    val secondaryTextColor = if (isDark) DarkTextSecondary else Color.Gray

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(bgGradient))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar with Server Config Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showServerConfig = true },
                    shape = RoundedCornerShape(20.dp),
                    color = if (isDark) DarkSurfaceVariant else Color.White,
                    border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFCCE0FF)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Dns,
                            contentDescription = null,
                            tint = if (isDark) Cyan else OceanBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Server Config",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDark) Cyan else OceanBlue
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Brand Hero Logo
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "RouteMate Logo",
                modifier = Modifier.size(100.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                "Create Your Account",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primaryTextColor
            )

            Text(
                "Join RouteMate and find riders for your next adventure.",
                fontSize = 12.sp,
                color = secondaryTextColor,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(4.dp))

            // Main Registration Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) DarkSurface else Color.White
                ),
                border = if (isDark) BorderStroke(1.dp, DarkBorder) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "Rider Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor
                    )

                    // Error Message Banner
                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    errorMessage ?: "",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Success Message Banner
                    AnimatedVisibility(visible = successMessage != null) {
                        Surface(
                            color = Color(0xFF168568).copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF168568),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    successMessage ?: "",
                                    color = Color(0xFF168568),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Full Name
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; errorMessage = null },
                        label = { Text("Full Name") },
                        placeholder = { Text("Enter your full name") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Email Address (Personal Gmail required)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMessage = null },
                        label = { Text("Personal Gmail Address") },
                        placeholder = { Text("yourname@gmail.com") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isOtpStep,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Phone Number
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { input ->
                            phone = input.filter { it.isDigit() }.take(10)
                            errorMessage = null
                        },
                        label = { Text("Mobile Number (10 Digits)") },
                        placeholder = { Text("9876543210") },
                        leadingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                                Text(" +91 ", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = primaryTextColor)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Password Field
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = null },
                        label = { Text("Password") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = secondaryTextColor
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Confirm Password Field
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; errorMessage = null },
                        label = { Text("Confirm Password") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                        },
                        trailingIcon = {
                            IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                Icon(
                                    if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = secondaryTextColor
                                )
                            }
                        },
                        visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Terms and Conditions Checkbox
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = termsAccepted,
                            onCheckedChange = { termsAccepted = it; errorMessage = null },
                            colors = CheckboxDefaults.colors(checkedColor = if (isDark) Cyan else OceanBlue)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "I accept the Terms and Conditions & Privacy Policy",
                            fontSize = 11.sp,
                            color = secondaryTextColor
                        )
                    }

                    if (!isOtpStep) {
                        // Send OTP & Create Account Button
                        Button(
                            onClick = {
                                val normalizedEmail = email.trim().lowercase()
                                val isGmail = normalizedEmail.endsWith("@gmail.com") || normalizedEmail.endsWith("@googlemail.com")
                                when {
                                    fullName.isBlank() -> errorMessage = "Please enter your full name."
                                    !android.util.Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches() || !isGmail ->
                                        errorMessage = "Please enter a valid personal Gmail address (@gmail.com)."
                                    phone.length != 10 -> errorMessage = "Mobile number must be exactly 10 digits."
                                    password.length < 6 -> errorMessage = "Password must be at least 6 characters."
                                    password != confirmPassword -> errorMessage = "Passwords do not match."
                                    !termsAccepted -> errorMessage = "You must accept the terms and conditions."
                                    else -> {
                                        isLoading = true
                                        errorMessage = null
                                        successMessage = null
                                        scope.launch {
                                            val dupCheck = authRepository.checkEmail(normalizedEmail)
                                            val dup = dupCheck.getOrNull()
                                            if (dup != null && !dup.available && dup.emailVerified) {
                                                isLoading = false
                                                errorMessage = dup.message ?: "This Gmail account is already registered. Please log in using your existing account."
                                                return@launch
                                            }
                                            try {
                                                val fbAuth = FirebaseAuth.getInstance()
                                                val fbUser = try {
                                                    fbAuth.createUserWithEmailAndPassword(normalizedEmail, password.trim()).await().user
                                                } catch (_: FirebaseAuthUserCollisionException) {
                                                    fbAuth.signInWithEmailAndPassword(normalizedEmail, password.trim()).await().user
                                                }
                                                if (fbUser == null) {
                                                    isLoading = false
                                                    errorMessage = "Unable to start Firebase verification. Please try again."
                                                    return@launch
                                                }
                                                fbUser.reload().await()
                                                if (fbUser.isEmailVerified) {
                                                    val idToken = fbUser.getIdToken(true).await().token
                                                    if (idToken.isNullOrBlank()) {
                                                        isLoading = false
                                                        errorMessage = "Failed to obtain Firebase verification token."
                                                        return@launch
                                                    }
                                                    val regRes = authRepository.registerWithFirebase(
                                                        email = normalizedEmail,
                                                        password = password.trim(),
                                                        fullName = fullName.trim(),
                                                        phone = phone.trim(),
                                                        city = null,
                                                        firebaseIdToken = idToken
                                                    )
                                                    fbAuth.signOut()
                                                    isLoading = false
                                                    regRes.fold(
                                                        onSuccess = {
                                                            successMessage = "Email successfully verified! Account registered."
                                                            delay(1000)
                                                            onSignInClick()
                                                        },
                                                        onFailure = { err ->
                                                            errorMessage = err.localizedMessage ?: "Registration failed."
                                                        }
                                                    )
                                                } else {
                                                    fbUser.sendEmailVerification().await()
                                                    isLoading = false
                                                    pendingOtpEmail = normalizedEmail
                                                    resendCooldownSec = 60
                                                    isOtpStep = true
                                                    successMessage = "Verification email sent. Please check your Gmail inbox."
                                                }
                                            } catch (fbEx: IllegalStateException) {
                                                isLoading = false
                                                errorMessage = "Firebase is not configured in this build (missing google-services.json)."
                                            } catch (ex: Exception) {
                                                isLoading = false
                                                errorMessage = ex.localizedMessage ?: "Failed to send Firebase verification email."
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) Cyan else OceanBlue,
                                contentColor = if (isDark) DeepNavy else Color.White
                            )
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = if (isDark) DeepNavy else Color.White
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Sending Verification Email...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            } else {
                                Text("Send OTP & Register", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    } else {
                        // Firebase Email Verification Section
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) DarkSurfaceVariant else IceBlue,
                            border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFCCE0FF))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Verify Your Gmail Address",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = primaryTextColor
                                )
                                Text(
                                    "We sent a verification link to $pendingOtpEmail. Please check your Gmail inbox (and Spam folder), click the link, then tap Continue below.",
                                    fontSize = 12.sp,
                                    color = secondaryTextColor
                                )
                                Button(
                                    onClick = {
                                        isLoading = true
                                        errorMessage = null
                                        scope.launch {
                                            try {
                                                val fbAuth = FirebaseAuth.getInstance()
                                                val fbUser = fbAuth.currentUser
                                                if (fbUser == null) {
                                                    isLoading = false
                                                    errorMessage = "Verification session expired. Please resend the verification email."
                                                    return@launch
                                                }
                                                fbUser.reload().await()
                                                if (!fbUser.isEmailVerified) {
                                                    isLoading = false
                                                    errorMessage = "Email not verified. Please click the verification link in your Gmail inbox."
                                                    return@launch
                                                }
                                                val idToken = fbUser.getIdToken(true).await().token
                                                if (idToken.isNullOrBlank()) {
                                                    isLoading = false
                                                    errorMessage = "Verification link expired or token unavailable. Please try again."
                                                    return@launch
                                                }
                                                val regRes = authRepository.registerWithFirebase(
                                                    email = pendingOtpEmail,
                                                    password = password.trim(),
                                                    fullName = fullName.trim(),
                                                    phone = phone.trim(),
                                                    city = null,
                                                    firebaseIdToken = idToken
                                                )
                                                fbAuth.signOut()
                                                isLoading = false
                                                regRes.fold(
                                                    onSuccess = {
                                                        successMessage = "Email successfully verified! Redirecting to Sign In..."
                                                        delay(1000)
                                                        onSignInClick()
                                                    },
                                                    onFailure = { err ->
                                                        errorMessage = err.localizedMessage ?: "Registration failed."
                                                    }
                                                )
                                            } catch (ex: Exception) {
                                                isLoading = false
                                                errorMessage = ex.localizedMessage ?: "Verification check failed."
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AccentGreen,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(if (isLoading) "Checking Verification..." else "I Have Verified My Gmail", fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            isOtpStep = false
                                            errorMessage = null
                                            successMessage = null
                                        },
                                        enabled = !isLoading
                                    ) {
                                        Text("Edit Gmail", fontSize = 12.sp)
                                    }
                                    TextButton(
                                        onClick = {
                                            isLoading = true
                                            errorMessage = null
                                            scope.launch {
                                                try {
                                                    val fbUser = FirebaseAuth.getInstance().currentUser
                                                    if (fbUser == null) {
                                                        isLoading = false
                                                        errorMessage = "Verification session expired. Tap Edit Gmail and try again."
                                                        return@launch
                                                    }
                                                    fbUser.sendEmailVerification().await()
                                                    isLoading = false
                                                    resendCooldownSec = 60
                                                    successMessage = "Verification email resent to $pendingOtpEmail. Please check your Gmail inbox."
                                                } catch (ex: Exception) {
                                                    isLoading = false
                                                    errorMessage = ex.localizedMessage ?: "Could not resend verification email."
                                                }
                                            }
                                        },
                                        enabled = !isLoading && resendCooldownSec == 0
                                    ) {
                                        Text(
                                            if (resendCooldownSec > 0) "Resend Email (${resendCooldownSec}s)" else "Resend Verification Email",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (resendCooldownSec == 0) (if (isDark) Cyan else OceanBlue) else secondaryTextColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Navigation back to Sign In
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Already have an account? ",
                    fontSize = 13.sp,
                    color = secondaryTextColor
                )
                Text(
                    "Sign In",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Cyan else OceanBlue,
                    modifier = Modifier.clickable { onSignInClick() }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showServerConfig) {
        ServerConfigDialog(
            onDismiss = { showServerConfig = false },
            onUrlSaved = { showServerConfig = false }
        )
    }
}

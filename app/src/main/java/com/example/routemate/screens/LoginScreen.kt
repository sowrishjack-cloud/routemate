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
import androidx.compose.foundation.text.KeyboardActions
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
import com.example.routemate.data.remote.SessionManager
import com.example.routemate.data.repository.AuthRepository
import com.example.routemate.data.repository.EmailNotVerifiedException
import com.example.routemate.models.AppSettingsState
import com.example.routemate.ui.theme.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onCreateAccountClick: () -> Unit
) {
    val context = LocalContext.current
    val isDark = AppSettingsState.isDarkMode
    val scope = rememberCoroutineScope()
    val sessionManager = remember { SessionManager.getInstance(context) }
    val authRepository = remember { AuthRepository(sessionManager) }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showServerConfig by remember { mutableStateOf(false) }

    // Unverified Gmail OTP flow inside LoginScreen
    var unverifiedEmail by remember { mutableStateOf<String?>(null) }
    var showOtpPrompt by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(showOtpPrompt, resendCooldownSec) {
        if (showOtpPrompt && resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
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

            Spacer(Modifier.height(10.dp))

            // Brand Hero Logo
            Image(
                painter = painterResource(id = R.drawable.app_logo),
                contentDescription = "RouteMate Logo",
                modifier = Modifier.size(110.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                "RouteMate",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primaryTextColor
            )

            Text(
                "Find Your Ride • Share Your Journey",
                fontSize = 13.sp,
                color = secondaryTextColor,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(4.dp))

            // Main Login Card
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
                        "Sign In",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor
                    )

                    Text(
                        "Enter your credentials to access your rider profile and teams.",
                        fontSize = 12.sp,
                        color = secondaryTextColor
                    )

                    // Error Message Banner
                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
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
                                if (errorMessage?.contains("Invalid email", ignoreCase = true) == true ||
                                    errorMessage?.contains("Unauthorized", ignoreCase = true) == true) {
                                    Spacer(Modifier.height(6.dp))
                                    TextButton(
                                        onClick = onCreateAccountClick,
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(
                                            "Don't have an account? Tap here to Register →",
                                            color = OceanBlue,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Email Field
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        label = { Text("Email Address") },
                        placeholder = { Text("rider@routemate.dev") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = if (isDark) Cyan else OceanBlue)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Password Field
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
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
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!isLoading) {
                                    performLogin(
                                        email, password, authRepository, scope,
                                        onLoading = { isLoading = it },
                                        onError = { errorMessage = it; infoMessage = null },
                                        onRequiresOtp = { targetEmail ->
                                            unverifiedEmail = targetEmail
                                        },
                                        onSuccess = onLoginSuccess
                                    )
                                }
                            }
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )

                    if (infoMessage != null) {
                        Text(
                            text = infoMessage ?: "",
                            color = AccentGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Offer inline Gmail verification if account exists but Gmail is unverified
                    if (unverifiedEmail != null && !showOtpPrompt) {
                        OutlinedButton(
                            onClick = {
                                val target = unverifiedEmail ?: email.trim().lowercase()
                                isLoading = true
                                errorMessage = null
                                scope.launch {
                                    val r = authRepository.sendOtp(target)
                                    isLoading = false
                                    r.fold(
                                        onSuccess = { info ->
                                            showOtpPrompt = true
                                            resendCooldownSec = info.resendCooldownSeconds.coerceIn(30, 60)
                                            infoMessage = "6-digit OTP sent to $target."
                                        },
                                        onFailure = { err ->
                                            errorMessage = err.localizedMessage ?: "Failed to send OTP."
                                            showOtpPrompt = true
                                        }
                                    )
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify Gmail Now", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (showOtpPrompt && unverifiedEmail != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) DarkSurfaceVariant else IceBlue,
                            border = BorderStroke(1.dp, if (isDark) DarkBorder else Color(0xFFCCE0FF))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Enter 6-digit OTP sent to ${unverifiedEmail}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryTextColor
                                )
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6); errorMessage = null },
                                    label = { Text("6-Digit OTP") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val target = unverifiedEmail ?: return@Button
                                            isLoading = true
                                            errorMessage = null
                                            scope.launch {
                                                val res = authRepository.verifyOtp(target, otpCode)
                                                isLoading = false
                                                res.fold(
                                                    onSuccess = {
                                                        AppSettingsState.activeTestNotification = "✨ Welcome, ${it.fullName}!"
                                                        onLoginSuccess()
                                                    },
                                                    onFailure = { err ->
                                                        errorMessage = err.localizedMessage ?: "Invalid or expired OTP."
                                                    }
                                                )
                                            }
                                        },
                                        enabled = !isLoading && otpCode.length == 6,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.White),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Verify Gmail", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    TextButton(
                                        onClick = {
                                            val target = unverifiedEmail ?: return@TextButton
                                            isLoading = true
                                            errorMessage = null
                                            scope.launch {
                                                val r = authRepository.sendOtp(target)
                                                isLoading = false
                                                r.fold(
                                                    onSuccess = { info ->
                                                        resendCooldownSec = info.resendCooldownSeconds.coerceIn(30, 60)
                                                        infoMessage = "New OTP sent to $target."
                                                    },
                                                    onFailure = { err ->
                                                        errorMessage = err.localizedMessage ?: "Could not resend OTP."
                                                    }
                                                )
                                            }
                                        },
                                        enabled = !isLoading && resendCooldownSec == 0
                                    ) {
                                        Text(
                                            if (resendCooldownSec > 0) "Resend (${resendCooldownSec}s)" else "Resend OTP",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sign In Button
                    Button(
                        onClick = {
                            unverifiedEmail = null
                            showOtpPrompt = false
                            performLogin(
                                email, password, authRepository, scope,
                                onLoading = { isLoading = it },
                                onError = { errorMessage = it; infoMessage = null },
                                onRequiresOtp = { targetEmail ->
                                    unverifiedEmail = targetEmail
                                },
                                onSuccess = onLoginSuccess
                            )
                        },
                        enabled = !isLoading && email.isNotBlank() && password.isNotBlank(),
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
                            Text("Signing in...", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        } else {
                            Text("Sign In to RouteMate", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Create Account Navigation below Sign In button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Don't have an account? ",
                    fontSize = 13.sp,
                    color = secondaryTextColor
                )
                Text(
                    "Create a new account",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Cyan else OceanBlue,
                    modifier = Modifier.clickable { onCreateAccountClick() }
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

private fun performLogin(
    email: String,
    pass: String,
    repository: AuthRepository,
    scope: CoroutineScope,
    onLoading: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onRequiresOtp: (String) -> Unit,
    onSuccess: () -> Unit
) {
    onLoading(true)
    onError(null)
    scope.launch {
        val result = repository.login(email.trim(), pass.trim())
        onLoading(false)
        result.fold(
            onSuccess = {
                AppSettingsState.activeTestNotification = "✨ Welcome back, ${it.fullName}!"
                onSuccess()
            },
            onFailure = { error ->
                if (error is EmailNotVerifiedException) {
                    onRequiresOtp(error.email)
                }
                onError(error.localizedMessage ?: "Login failed. Check server connection.")
            }
        )
    }
}

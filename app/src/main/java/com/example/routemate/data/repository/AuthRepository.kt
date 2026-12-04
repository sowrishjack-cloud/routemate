package com.example.routemate.data.repository

import com.example.routemate.data.remote.*

class EmailNotVerifiedException(
    val email: String,
    message: String
) : Exception(message)

class AuthRepository(private val sessionManager: SessionManager) {

    suspend fun login(email: String, password: String): Result<UserDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.login(LoginRequest(email.trim().lowercase(), password.trim()))
            if (response.isSuccess && response.data != null) {
                val data = response.data
                sessionManager.saveAuth(
                    token = data.token,
                    userId = data.user.id,
                    email = data.user.email,
                    name = data.user.fullName,
                    city = data.user.cityState,
                    profileCompleted = data.user.profileCompleted
                )
                NetworkStateHolder.markOnline()
                Result.success(data.user)
            } else {
                Result.failure(Exception(response.message ?: "Invalid email or password."))
            }
        } catch (e: Exception) {
            val errBody = if (e is retrofit2.HttpException) {
                try { e.response()?.errorBody()?.string() } catch (_: Throwable) { null }
            } else null
            val serverMessage = extractErrorMessageFromJson(errBody)

            if (e is retrofit2.HttpException && e.code() == 403 && !errBody.isNullOrBlank()) {
                val requiresOtp = try {
                    val root = org.json.JSONObject(errBody)
                    val errs = root.optJSONObject("errors")
                    errs?.optBoolean("requires_otp_verification", false) == true
                } catch (_: Throwable) { false }
                if (requiresOtp) {
                    val unverifiedEmail = try {
                        org.json.JSONObject(errBody).optJSONObject("errors")?.optString("email", email.trim().lowercase())
                            ?: email.trim().lowercase()
                    } catch (_: Throwable) { email.trim().lowercase() }
                    return Result.failure(
                        EmailNotVerifiedException(
                            email = unverifiedEmail,
                            message = serverMessage ?: "Gmail not verified. Please verify your Gmail with OTP before logging in."
                        )
                    )
                }
            }

            val msg = serverMessage ?: e.localizedMessage ?: e.message ?: "Login failed"
            if (e is retrofit2.HttpException && e.code() == 401) {
                Result.failure(Exception(serverMessage ?: "Invalid email or password. If you haven't created an account yet, tap 'Create a new account' below to register."))
            } else if (e is java.io.IOException) {
                NetworkStateHolder.markOffline("Cannot reach RouteMate backend server")
                Result.failure(Exception("Cannot reach backend server (${e.localizedMessage ?: "network error"}). Ensure Wi-Fi and XAMPP Apache/MySQL are running."))
            } else {
                Result.failure(Exception(msg))
            }
        }
    }

    suspend fun checkEmail(email: String): Result<CheckEmailResponseDto> {
        return try {
            val response = RetrofitClient.getApiService().checkEmail(CheckEmailRequest(email.trim().lowercase()))
            if (response.isSuccess && response.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Could not verify email availability"))
            }
        } catch (e: Exception) {
            val serverMessage = extractErrorMessage(e)
            if (e is java.io.IOException) {
                NetworkStateHolder.markOffline("Cannot reach RouteMate backend server")
                Result.failure(Exception("Cannot reach backend server. Ensure Wi-Fi and XAMPP Apache/MySQL are running."))
            } else {
                Result.failure(Exception(serverMessage ?: e.localizedMessage ?: "Email check failed"))
            }
        }
    }

    suspend fun registerWithFirebase(
        email: String,
        password: String,
        fullName: String,
        phone: String?,
        city: String?,
        firebaseIdToken: String
    ): Result<UserDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.register(
                RegisterRequest(
                    email = email.trim().lowercase(),
                    password = password.trim(),
                    fullName = fullName.trim(),
                    phoneNumber = phone?.trim(),
                    cityState = city?.trim(),
                    firebaseIdToken = firebaseIdToken
                )
            )
            if (response.isSuccess && response.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(response.data.user)
            } else {
                Result.failure(Exception(response.message ?: "Registration failed"))
            }
        } catch (e: Exception) {
            val serverMessage = extractErrorMessage(e)
            if (e is java.io.IOException) {
                NetworkStateHolder.markOffline("Cannot reach RouteMate backend server")
                Result.failure(Exception("Cannot reach backend server (${e.localizedMessage ?: "network error"}). Ensure Wi-Fi and XAMPP Apache/MySQL are running."))
            } else {
                Result.failure(Exception(serverMessage ?: e.localizedMessage ?: "Registration failed"))
            }
        }
    }

    suspend fun sendOtp(email: String): Result<SendOtpResponseDto> {
        return try {
            val response = RetrofitClient.getApiService().sendOtp(SendOtpRequest(email.trim().lowercase()))
            if (response.isSuccess && response.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to send OTP"))
            }
        } catch (e: Exception) {
            val serverMessage = extractErrorMessage(e)
            if (e is java.io.IOException) {
                NetworkStateHolder.markOffline("Cannot reach RouteMate backend server")
                Result.failure(Exception("Cannot reach backend server. Ensure Wi-Fi and XAMPP Apache/MySQL are running."))
            } else {
                Result.failure(Exception(serverMessage ?: e.localizedMessage ?: "Failed to send OTP"))
            }
        }
    }

    suspend fun verifyOtp(email: String, otp: String, saveSession: Boolean = true): Result<UserDto> {
        return try {
            val response = RetrofitClient.getApiService().verifyOtp(
                VerifyOtpRequest(email.trim().lowercase(), otp.trim())
            )
            if (response.isSuccess && response.data != null) {
                val data = response.data
                if (saveSession) {
                    sessionManager.saveAuth(
                        token = data.token,
                        userId = data.user.id,
                        email = data.user.email,
                        name = data.user.fullName,
                        city = data.user.cityState,
                        profileCompleted = data.user.profileCompleted
                    )
                }
                NetworkStateHolder.markOnline()
                Result.success(data.user)
            } else {
                Result.failure(Exception(response.message ?: "OTP verification failed"))
            }
        } catch (e: Exception) {
            val serverMessage = extractErrorMessage(e)
            if (e is java.io.IOException) {
                NetworkStateHolder.markOffline("Cannot reach RouteMate backend server")
                Result.failure(Exception("Cannot reach backend server. Ensure Wi-Fi and XAMPP Apache/MySQL are running."))
            } else {
                Result.failure(Exception(serverMessage ?: e.localizedMessage ?: "OTP verification failed"))
            }
        }
    }

    private fun extractErrorMessage(e: Exception): String? {
        if (e is retrofit2.HttpException) {
            return try {
                extractErrorMessageFromJson(e.response()?.errorBody()?.string())
            } catch (_: Throwable) {
                null
            }
        }
        return null
    }

    private fun extractErrorMessageFromJson(errBody: String?): String? {
        if (errBody.isNullOrBlank()) return null
        return try {
            org.json.JSONObject(errBody).optString("message", "").takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    fun logout() {
        sessionManager.clearSession()
    }
}

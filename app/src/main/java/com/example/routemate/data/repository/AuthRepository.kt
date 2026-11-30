package com.example.routemate.data.repository

import com.example.routemate.data.remote.*

class AuthRepository(private val sessionManager: SessionManager) {

    suspend fun login(email: String, password: String): Result<UserDto> {
        val cleanEmail = email.trim().lowercase()
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.login(LoginRequest(email.trim(), password.trim()))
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
            val serverMessage = extractErrorMessage(e)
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

    suspend fun register(email: String, password: String, fullName: String, phone: String?, city: String?): Result<UserDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.register(RegisterRequest(email.trim(), password.trim(), fullName.trim(), phone, city))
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

    private fun extractErrorMessage(e: Exception): String? {
        if (e is retrofit2.HttpException) {
            return try {
                val errBody = e.response()?.errorBody()?.string()
                if (!errBody.isNullOrBlank()) {
                    org.json.JSONObject(errBody).optString("message", "").takeIf { it.isNotBlank() }
                } else null
            } catch (_: Throwable) {
                null
            }
        }
        return null
    }

    fun logout() {
        sessionManager.clearSession()
    }
}

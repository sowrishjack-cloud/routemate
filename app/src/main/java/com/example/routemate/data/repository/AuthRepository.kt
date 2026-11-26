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
                    city = data.user.cityState
                )
                NetworkStateHolder.markOnline()
                Result.success(data.user)
            } else {
                Result.failure(Exception(response.message ?: "Invalid email or password."))
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: e.message ?: ""
            if (msg.contains("401") || msg.contains("Unauthorized", ignoreCase = true)) {
                Result.failure(Exception("Invalid email or password. If you haven't created an account yet, tap 'Create a new account' below to register."))
            } else {
                // Local session fallback if backend server is unreachable or offline
                val namePart = cleanEmail.substringBefore("@").replace(".", " ").replace("_", " ")
                val cleanName = if (namePart.isNotBlank()) {
                    namePart.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                } else {
                    "Rider"
                }

                val userHash = cleanEmail.hashCode().let { if (it < 0) -it else it }
                val newUserId = (userHash % 1000) + 10

                sessionManager.saveAuth(
                    token = "local_jwt_token_$cleanEmail",
                    userId = newUserId,
                    email = cleanEmail,
                    name = cleanName
                )
                NetworkStateHolder.markOffline("Local session created for $cleanEmail")
                Result.success(UserDto(newUserId, cleanEmail, cleanName, "+91 98765 00000", 25, "Local City"))
            }
        }
    }

    suspend fun register(email: String, password: String, fullName: String, phone: String?, city: String?): Result<UserDto> {
        val cleanEmail = email.trim().lowercase()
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
                    city = data.user.cityState
                )
                NetworkStateHolder.markOnline()
                Result.success(data.user)
            } else {
                Result.failure(Exception(response.message ?: "Registration failed"))
            }
        } catch (e: Exception) {
            // Local fallback session if backend is unreachable
            val userHash = cleanEmail.hashCode().let { if (it < 0) -it else it }
            val newUserId = (userHash % 1000) + 10
            sessionManager.saveAuth(
                token = "local_jwt_token_$cleanEmail",
                userId = newUserId,
                email = cleanEmail,
                name = fullName.trim()
            )
            NetworkStateHolder.markOffline("Registered in local mode")
            Result.success(UserDto(newUserId, cleanEmail, fullName.trim(), phone ?: "+91 98765 00000", 25, city ?: "Local City"))
        }
    }

    fun logout() {
        sessionManager.clearSession()
    }
}

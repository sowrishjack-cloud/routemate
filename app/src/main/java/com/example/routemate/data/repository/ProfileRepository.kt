package com.example.routemate.data.repository

import com.example.routemate.data.remote.ProfileDto
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.data.remote.UploadPhotoRequest
import com.example.routemate.data.remote.UploadPhotoResponseDto
import org.json.JSONObject
import retrofit2.HttpException

class ProfileValidationException(
    override val message: String,
    val fieldErrors: Map<String, String> = emptyMap(),
    val httpCode: Int = 422
) : Exception(message)

class ProfileRepository {
    private val apiService get() = RetrofitClient.getApiService()

    suspend fun getProfile(): Result<ProfileDto> {
        return try {
            val response = apiService.getProfile()
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load profile"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpException(e, "Failed to load profile"))
        }
    }

    suspend fun updateProfile(profile: ProfileDto): Result<ProfileDto> {
        return try {
            val response = apiService.updateProfile(profile)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to update profile"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpException(e, "Failed to update profile"))
        }
    }

    suspend fun uploadProfilePhoto(base64: String): Result<UploadPhotoResponseDto> {
        return try {
            val response = apiService.uploadProfilePhoto(UploadPhotoRequest(photoBase64 = base64))
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to upload profile photo"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpException(e, "Failed to upload profile photo"))
        }
    }

    private fun parseHttpException(e: Exception, fallback: String): Exception {
        if (e is HttpException) {
            return try {
                val raw = e.response()?.errorBody()?.string()
                if (!raw.isNullOrBlank()) {
                    val obj = JSONObject(raw)
                    val msg = obj.optString("message", "").ifBlank { fallback }
                    val fieldMap = mutableMapOf<String, String>()
                    val errObj = obj.optJSONObject("errors")
                    if (errObj != null) {
                        val keys = errObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val arr = errObj.optJSONArray(k)
                            val first = arr?.optString(0)?.takeIf { it.isNotBlank() }
                                ?: errObj.optString(k, "").takeIf { it.isNotBlank() }
                            if (first != null) {
                                fieldMap[k] = first
                            }
                        }
                    }
                    ProfileValidationException(msg, fieldMap, e.code())
                } else {
                    Exception(e.localizedMessage ?: fallback, e)
                }
            } catch (_: Throwable) {
                Exception(e.localizedMessage ?: fallback, e)
            }
        }
        return if (e is java.io.IOException) {
            Exception("Cannot reach RouteMate backend server (${e.localizedMessage ?: "network error"}).", e)
        } else {
            e
        }
    }
}

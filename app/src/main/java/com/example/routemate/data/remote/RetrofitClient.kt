package com.example.routemate.data.remote

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private var sessionManager: SessionManager? = null
    @Volatile
    private var apiServiceInstance: ApiService? = null
    @Volatile
    private var uploadApiServiceInstance: ApiService? = null
    @Volatile
    private var binaryClientInstance: OkHttpClient? = null
    private var appContext: Context? = null
    private val refreshLock = Any()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        sessionManager = SessionManager.getInstance(context)
        ApiConstants.init(context)
    }

    fun getApiService(): ApiService {
        return apiServiceInstance ?: synchronized(this) {
            apiServiceInstance ?: buildRetrofit(buildHttpClient(logBody = true)).create(ApiService::class.java).also {
                apiServiceInstance = it
            }
        }
    }

    fun getUploadApiService(): ApiService {
        return uploadApiServiceInstance ?: synchronized(this) {
            uploadApiServiceInstance ?: buildRetrofit(getAuthenticatedHttpClient()).create(ApiService::class.java).also {
                uploadApiServiceInstance = it
            }
        }
    }

    fun getAuthenticatedHttpClient(): OkHttpClient {
        return binaryClientInstance ?: synchronized(this) {
            binaryClientInstance ?: buildHttpClient(logBody = false).also {
                binaryClientInstance = it
            }
        }
    }

    fun refreshApiService() {
        synchronized(this) {
            apiServiceInstance = null
            uploadApiServiceInstance = null
            binaryClientInstance = null
        }
    }

    fun resolveMediaUrl(urlOrPath: String?): String? {
        if (urlOrPath.isNullOrBlank()) return null
        val trimmed = urlOrPath.trim()
        if (trimmed.startsWith("ic_avatar_")) return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        val cleanPath = trimmed.removePrefix("/")
        val base = ApiConstants.BASE_URL
        return if (base.endsWith("/")) base + cleanPath else "$base/$cleanPath"
    }

    private fun buildHttpClient(logBody: Boolean): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (logBody) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.HEADERS
        }

        val authInterceptor = AuthInterceptor {
            sessionManager?.getToken()
        }

        val timeoutSec = if (logBody) 30L else 60L

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor { chain ->
                val req = chain.request()
                val res = chain.proceed(req)

                // Automatic 401 JWT refresh + single retry
                if (res.code == 401 && !req.url.encodedPath.contains("auth/refresh") && !req.url.encodedPath.contains("auth/login")) {
                    val sm = sessionManager
                    val currentToken = sm?.getToken()
                    if (!currentToken.isNullOrBlank() && currentToken != "guest_session_token") {
                        val newToken = attemptTokenRefresh(currentToken, sm)
                        if (!newToken.isNullOrBlank()) {
                            res.close()
                            val retried = req.newBuilder()
                                .header("Authorization", "Bearer $newToken")
                                .build()
                            return@addInterceptor chain.proceed(retried)
                        }
                    }
                }
                res
            }
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun buildRetrofit(client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(ApiConstants.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private fun attemptTokenRefresh(oldToken: String, sm: SessionManager): String? {
        synchronized(refreshLock) {
            val latestToken = sm.getToken()
            if (!latestToken.isNullOrBlank() && latestToken != oldToken) {
                return latestToken
            }
            return try {
                val refreshUrl = ApiConstants.BASE_URL.trimEnd('/') + "/auth/refresh"
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
                val body = JSONObject().put("token", oldToken).toString()
                    .toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url(refreshUrl)
                    .post(body)
                    .header("Authorization", "Bearer $oldToken")
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val json = JSONObject(response.body?.string() ?: "{}")
                        val data = json.optJSONObject("data")
                        val newToken = data?.optString("token", "")?.takeIf { it.isNotBlank() }
                        val userObj = data?.optJSONObject("user")
                        if (newToken != null && userObj != null) {
                            sm.saveAuth(
                                token = newToken,
                                userId = userObj.optInt("id", sm.getUserId()),
                                email = userObj.optString("email", sm.getUserEmail() ?: ""),
                                name = userObj.optString("name", sm.getUserName() ?: ""),
                                city = userObj.optString("city_state", sm.getCity() ?: "")
                            )
                            return newToken
                        }
                    }
                    if (response.code == 401) {
                        sm.clearSession()
                    }
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
}

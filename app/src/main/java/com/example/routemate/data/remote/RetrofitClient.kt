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
    private var appContext: Context? = null
    private val refreshLock = Any()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        sessionManager = SessionManager.getInstance(context)
        ApiConstants.init(context)
    }

    fun getApiService(): ApiService {
        return apiServiceInstance ?: synchronized(this) {
            apiServiceInstance ?: buildRetrofit().create(ApiService::class.java).also {
                apiServiceInstance = it
            }
        }
    }

    fun refreshApiService() {
        synchronized(this) {
            apiServiceInstance = null
        }
    }

    fun resolveMediaUrl(urlOrPath: String?): String? {
        if (urlOrPath.isNullOrBlank()) return null
        if (urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://")) {
            return urlOrPath
        }
        val cleanPath = urlOrPath.removePrefix("/")
        val base = ApiConstants.BASE_URL
        return if (base.endsWith("/")) base + cleanPath else "$base/$cleanPath"
    }

    private fun buildRetrofit(): Retrofit {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val authInterceptor = AuthInterceptor {
            sessionManager?.getToken()
        }

        val okHttpClient = OkHttpClient.Builder()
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
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(ApiConstants.BASE_URL)
            .client(okHttpClient)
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

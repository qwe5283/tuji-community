package com.xiaohongshu.app.core.net

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private const val TIMEOUT_SECONDS = 15L

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        isLenient = true
    }

    private val contentType = "application/json; charset=utf-8".toMediaType()

    private fun converterFactory() = json.asConverterFactory(contentType)

    private class AuthInterceptor(private val tokenProvider: TokenProvider) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val token = tokenProvider.token()
            val request = if (token.isNullOrBlank()) {
                chain.request()
            } else {
                chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            }
            return chain.proceed(request)
        }
    }

    private class SessionExpiryInterceptor(
        private val notifier: SessionExpiryNotifier,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val response = chain.proceed(chain.request())
            if (response.code == 401) {
                notifier.notifyExpired()
                return response
            }
            val bodyCode = runCatching {
                val text = response.peekBody(8192).string()
                if (text.isBlank()) return@runCatching null
                val obj = json.parseToJsonElement(text) as? JsonObject ?: return@runCatching null
                obj["code"]?.jsonPrimitive?.content?.toIntOrNull()
            }.getOrNull()
            if (bodyCode != null && bodyCode in EXPIRY_CODES && response.request.header("Authorization") != null) {
                notifier.notifyExpired()
            }
            return response
        }
    }

    private val EXPIRY_CODES = setOf(CODE_USER_DISABLED, CODE_NOT_LOGGED_IN, CODE_TOKEN_EXPIRED, CODE_TOKEN_INVALID)

    fun create(
        baseUrl: String,
        tokenProvider: TokenProvider,
        sessionExpiryNotifier: SessionExpiryNotifier,
        debugLogging: Boolean,
    ): Apis {
        val logging = HttpLoggingInterceptor().apply {
            level = if (debugLogging) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        fun buildClient(timeoutSeconds: Long): OkHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(SessionExpiryInterceptor(sessionExpiryNotifier))
            .addInterceptor(logging)
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun buildRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
            .baseUrl(baseUrl.ensureTrailingSlash())
            .client(client)
            .addConverterFactory(converterFactory())
            .build()

        val http = buildClient(TIMEOUT_SECONDS)
        val default = buildRetrofit(http)

        return Apis(
            evictIdleConnections = http.connectionPool::evictAll,
            user = default.create(com.xiaohongshu.app.data.api.UserApi::class.java),
            post = default.create(com.xiaohongshu.app.data.api.PostApi::class.java),
            comment = default.create(com.xiaohongshu.app.data.api.CommentApi::class.java),
            like = default.create(com.xiaohongshu.app.data.api.LikeApi::class.java),
            collect = default.create(com.xiaohongshu.app.data.api.CollectApi::class.java),
            follow = default.create(com.xiaohongshu.app.data.api.FollowApi::class.java),
            notification = default.create(com.xiaohongshu.app.data.api.NotificationApi::class.java),
            chat = default.create(com.xiaohongshu.app.data.api.ChatApi::class.java),
            upload = default.create(com.xiaohongshu.app.data.api.UploadApi::class.java),
        )
    }

    private fun String.ensureTrailingSlash(): String = if (endsWith("/")) this else "$this/"
}

data class Apis(
    val evictIdleConnections: () -> Unit,
    val user: com.xiaohongshu.app.data.api.UserApi,
    val post: com.xiaohongshu.app.data.api.PostApi,
    val comment: com.xiaohongshu.app.data.api.CommentApi,
    val like: com.xiaohongshu.app.data.api.LikeApi,
    val collect: com.xiaohongshu.app.data.api.CollectApi,
    val follow: com.xiaohongshu.app.data.api.FollowApi,
    val notification: com.xiaohongshu.app.data.api.NotificationApi,
    val chat: com.xiaohongshu.app.data.api.ChatApi,
    val upload: com.xiaohongshu.app.data.api.UploadApi,
)

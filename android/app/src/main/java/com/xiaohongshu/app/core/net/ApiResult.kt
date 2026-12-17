package com.xiaohongshu.app.core.net

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@kotlinx.serialization.Serializable
data class ApiEnvelope<T>(
    val code: Int = 0,
    val message: String = "",
    val data: T? = null,
    val timestamp: Long = 0L,
)

sealed interface ApiResult<out T> {

    data class Ok<T>(val data: T) : ApiResult<T>

    data class Biz(val code: Int, val message: String) : ApiResult<Nothing>

    data object Unauthorized : ApiResult<Nothing>

    data class Network(val cause: Throwable) : ApiResult<Nothing>

    data class Server(val status: Int, val message: String) : ApiResult<Nothing>
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Ok)?.data

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Ok -> ApiResult.Ok(transform(data))
    is ApiResult.Biz -> this
    is ApiResult.Server -> this
    is ApiResult.Network -> this
    ApiResult.Unauthorized -> ApiResult.Unauthorized
}

inline fun <T> ApiResult<T>.onOk(block: (T) -> Unit): ApiResult<T> {
    if (this is ApiResult.Ok) block(data)
    return this
}

inline fun <T> ApiResult<T>.onFailure(block: (ApiResult<Nothing>) -> Unit): ApiResult<T> {
    when (this) {
        is ApiResult.Ok -> Unit
        is ApiResult.Biz -> block(this)
        is ApiResult.Server -> block(this)
        is ApiResult.Network -> block(this)
        ApiResult.Unauthorized -> block(ApiResult.Unauthorized)
    }
    return this
}

val ApiResult<*>.isOk: Boolean get() = this is ApiResult.Ok

fun ApiResult<*>.userMessage(): String = when (this) {
    is ApiResult.Ok -> ""
    is ApiResult.Biz -> message.ifBlank { "操作失败，请稍后重试" }
    is ApiResult.Server -> "服务异常，请稍后重试"
    is ApiResult.Network -> when (cause) {
        is SocketTimeoutException -> "请求超时，请检查网络"
        is UnknownHostException -> "网络连接失败，请检查网络"
        else -> "网络异常，请稍后重试"
    }
    ApiResult.Unauthorized -> "登录已过期，请重新登录"
}

suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Ok(block())
} catch (e: CancellationException) {
    throw e
} catch (e: ApiException) {
    when {
        e.code == CODE_NOT_LOGGED_IN || e.code == CODE_TOKEN_EXPIRED || e.code == CODE_TOKEN_INVALID ->
            ApiResult.Unauthorized
        else -> ApiResult.Biz(e.code, e.message ?: "操作失败")
    }
} catch (e: HttpException) {

    e.toApiResultFromErrorBody()
        ?: if (e.code() == 401) ApiResult.Unauthorized else ApiResult.Server(e.code(), e.message())
} catch (e: IOException) {
    ApiResult.Network(e)
} catch (e: Exception) {
    ApiResult.Server(-1, e.message ?: "未知错误")
}

private fun HttpException.toApiResultFromErrorBody(): ApiResult<Nothing>? {

    if (code() !in 400..499) return null
    val raw = runCatching { response()?.errorBody()?.string() }.getOrNull()
    if (raw.isNullOrBlank()) return null
    val obj = runCatching { ApiClient.json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return null
    val code = obj["code"]?.jsonPrimitive?.content?.toIntOrNull() ?: return null
    if (code == CODE_SUCCESS || code == 0) return null
    val message = obj["message"]?.jsonPrimitive?.content.orEmpty()
    return when (code) {
        CODE_NOT_LOGGED_IN, CODE_TOKEN_EXPIRED, CODE_TOKEN_INVALID -> ApiResult.Unauthorized
        else -> ApiResult.Biz(code, message.ifBlank { "操作失败" })
    }
}

class ApiException(val code: Int, message: String) : Exception(message)

const val CODE_SUCCESS = 200
const val CODE_USER_DISABLED = 1004
const val CODE_NOT_LOGGED_IN = 1005
const val CODE_TOKEN_EXPIRED = 1006
const val CODE_TOKEN_INVALID = 1007
const val CODE_POST_NOT_FOUND = 2001
const val CODE_POST_DELETED = 2002
const val CODE_IMAGE_LIMIT = 2004
const val CODE_NEED_MEDIA = 2005
const val CODE_PARAM_ERROR = 5001

object Code {
    const val SUCCESS = CODE_SUCCESS
    const val NOT_LOGGED_IN = CODE_NOT_LOGGED_IN
    const val TOKEN_EXPIRED = CODE_TOKEN_EXPIRED
    const val TOKEN_INVALID = CODE_TOKEN_INVALID
    const val USER_EXISTS = 1003
    const val POST_NOT_FOUND = CODE_POST_NOT_FOUND
    const val POST_DELETED = CODE_POST_DELETED
    const val NO_PERMISSION_POST = 2003
    const val IMAGE_LIMIT = CODE_IMAGE_LIMIT
    const val NEED_MEDIA = CODE_NEED_MEDIA
    const val COMMENT_NOT_FOUND = 3001
    const val COMMENT_DELETED = 3002
    const val UPLOAD_FAILED = 4001
    const val PARAM_ERROR = CODE_PARAM_ERROR
    const val PARAM_MISSING = 5002
    const val ALREADY_FOLLOWED = 6001
    const val NOT_FOLLOWED = 6002
    const val CANNOT_FOLLOW_SELF = 6003
}

fun <T> ApiEnvelope<T>.unwrap(): T {
    if (code == CODE_SUCCESS) {
        @Suppress("UNCHECKED_CAST")
        return data as T
    }
    if (code == CODE_NOT_LOGGED_IN || code == CODE_TOKEN_EXPIRED || code == CODE_TOKEN_INVALID) {
        throw ApiException(code, message)
    }
    throw ApiException(code, message.ifBlank { "操作失败" })
}

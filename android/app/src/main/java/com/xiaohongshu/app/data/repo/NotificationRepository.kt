package com.xiaohongshu.app.data.repo

import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.apiCall
import com.xiaohongshu.app.core.net.map
import com.xiaohongshu.app.core.net.unwrap
import com.xiaohongshu.app.data.api.NotificationApi
import com.xiaohongshu.app.data.api.UploadApi
import com.xiaohongshu.app.data.dto.NotificationCategory
import com.xiaohongshu.app.data.mapper.*
import com.xiaohongshu.app.domain.model.NotificationItem
import com.xiaohongshu.app.domain.model.Paged
import com.xiaohongshu.app.domain.model.UnreadCounts
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class NotificationRepository(private val notificationApi: NotificationApi) {

    private val readYourWrites = Mutex()

    suspend fun unreadCounts(): ApiResult<UnreadCounts> = readYourWrites.withLock {
        apiCall {
            notificationApi.unreadCount().unwrap()
        }.map { it.toDomain() }
    }

    suspend fun list(
        category: NotificationCategory,
        page: Int,
        pageSize: Int,
    ): ApiResult<Paged<NotificationItem>> = apiCall {
        notificationApi.list(
            pageNum = page,
            pageSize = pageSize,
            category = category.value,
            type = null,
        ).unwrap()
    }.map { it.toNotificationPage() }

    suspend fun markRead(id: Long): ApiResult<Unit> = readYourWrites.withLock {
        apiCall { notificationApi.markRead(id).unwrap() }
    }

    suspend fun markAllRead(category: NotificationCategory? = null): ApiResult<Unit> = readYourWrites.withLock {
        apiCall {
            notificationApi.markAllRead(category?.value).unwrap()
        }
    }
}

class UploadRepository(private val uploadApi: UploadApi) {

    suspend fun uploadImage(file: File, mimeType: String = "image/*"): ApiResult<String> =
        uploadMultipart(file, mimeType)

    private suspend fun uploadMultipart(
        file: File,
        mimeType: String,
    ): ApiResult<String> {
        val part = MultipartBody.Part.createFormData(
            name = "file",
            filename = file.name,
            body = file.asRequestBody(mimeType.toMediaType()),
        )
        return apiCall {
            uploadApi.uploadImage(part).unwrap()
        }.map { it.url }
    }

    suspend fun uploadBytes(bytes: ByteArray, filename: String, mimeType: String): ApiResult<String> {
        val part = MultipartBody.Part.createFormData(
            name = "file",
            filename = filename,
            body = bytes.toRequestBody(mimeType.toMediaType()),
        )
        return apiCall { uploadApi.uploadImage(part).unwrap() }.map { it.url }
    }
}

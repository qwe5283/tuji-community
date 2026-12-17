package com.xiaohongshu.app.feature.publish

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.Code
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.publish.DraftMedia
import com.xiaohongshu.app.core.publish.PublishDraft
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.repo.PostRepository
import com.xiaohongshu.app.data.repo.UploadRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

internal const val MsgTitleRequired = "请输入笔记标题"

internal const val MsgTitleTooLong = "标题不能超过200个字符"

internal const val MsgNeedMedia = "笔记必须包含至少一张图片"

internal const val MsgImageLimit = "最多上传9张图片"

internal const val MsgPublishSuccess = "发布成功！"

internal const val MsgKeepLastImage = "至少保留一张图片"

class PublishViewModel(
    private val draft: PublishDraft,
    private val uploads: UploadRepository,
    private val posts: PostRepository,
    private val toasts: ToastController,
) : ViewModel() {

    var title by mutableStateOf("")
        private set

    var content by mutableStateOf("")
        private set

    var showDiscardConfirm by mutableStateOf(false)
        private set

    var showAddMediaSheet by mutableStateOf(false)
        private set

    val media: List<DraftMedia> get() = draft.media

    val submitting: StateFlow<Boolean> = draft.submitting

    val error: StateFlow<String> = draft.error

    fun onTitleChange(value: String) {
        title = value

        if (draft.error.value.isNotEmpty()) draft.setError("")
    }

    fun onContentChange(value: String) {
        content = value.take(PublishDraft.MAX_CONTENT)
    }

    fun clearError() {
        draft.setError("")
    }

    fun onMediaAcquired(items: List<DraftMedia>) {
        if (draft.submitting.value) return

        val result = draft.acceptImages(items)
        if (result.imageOverflow) toasts.show(MsgImageLimit)
        if (result.accepted > 0 && draft.error.value.isNotEmpty()) draft.setError("")
    }

    fun removeMedia(index: Int) {

        if (draft.submitting.value) return
        if (draft.media.size <= 1) {
            toasts.show(MsgKeepLastImage)
            return
        }
        draft.removeAt(index)
    }

    fun openAddMediaSheet() {
        if (draft.submitting.value) return

        if (draft.imageCount >= PublishDraft.MAX_IMAGE) {
            toasts.show(MsgImageLimit)
            return
        }
        showAddMediaSheet = true
    }

    fun dismissAddMediaSheet() {
        showAddMediaSheet = false
    }
    fun onBackPressed() {
        if (draft.submitting.value) return // 提交中 ← 不可返回
        showDiscardConfirm = true
    }

    fun dismissDiscardConfirm() {
        showDiscardConfirm = false
    }

    fun discardDraft() {
        showDiscardConfirm = false
        draft.reset()
    }

    fun submit(onSuccess: () -> Unit) {
        if (draft.submitting.value) return
        val normalizedTitle = title.trim()
        validate(normalizedTitle)?.let { message ->
            draft.setError(message)
            return
        }
        viewModelScope.launch { runSubmit(normalizedTitle, onSuccess) }
    }

    private fun validate(normalizedTitle: String): String? = when {
        normalizedTitle.isEmpty() -> MsgTitleRequired
        normalizedTitle.length > PublishDraft.MAX_TITLE -> MsgTitleTooLong
        draft.media.isEmpty() -> MsgNeedMedia
        else -> null
    }

    private suspend fun runSubmit(normalizedTitle: String, onSuccess: () -> Unit) {
        draft.setError("")
        draft.setSubmitting(true)

        draft.media.forEachIndexed { index, item ->
            if (item.remoteUrl.isNotBlank()) return@forEachIndexed
            draft.updateMedia(index) { it.copy(uploading = true, failed = false) }

            val file = File(item.localPath)
            val result = uploads.uploadImage(file, item.mimeType)

            when (result) {
                is ApiResult.Ok -> draft.updateMedia(index) {
                    it.copy(remoteUrl = result.data, uploading = false, failed = false)
                }

                else -> {
                    draft.updateMedia(index) { it.copy(uploading = false, failed = true) }
                    draft.setError(publishErrorMessage(result))
                    draft.setSubmitting(false)
                    return
                }
            }
        }

        if (draft.hasPendingUpload) {
            draft.setError("图片上传失败，请重试")
            draft.setSubmitting(false)
            return
        }
        val created = posts.create(
            title = normalizedTitle,
            content = content.trim(),
            imageUrls = draft.remoteImageUrls(),
        )

        when (created) {
            is ApiResult.Ok -> {

                draft.reset()
                toasts.show(MsgPublishSuccess)
                onSuccess()
            }

            else -> {
                draft.setSubmitting(false)

                if (created is ApiResult.Biz && created.code == Code.IMAGE_LIMIT) {
                    toasts.show(MsgImageLimit)
                    draft.setError("")
                } else {
                    draft.setError(publishErrorMessage(created))
                }
            }
        }
    }

    private fun publishErrorMessage(result: ApiResult<*>): String = when (result) {
        is ApiResult.Biz -> when (result.code) {
            Code.NEED_MEDIA -> MsgNeedMedia
            Code.IMAGE_LIMIT -> MsgImageLimit
            else -> result.userMessage()
        }

        else -> result.userMessage()
    }
}

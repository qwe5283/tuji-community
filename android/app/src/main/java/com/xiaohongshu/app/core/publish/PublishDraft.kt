package com.xiaohongshu.app.core.publish

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DraftMedia(

    val localPath: String,
    val mimeType: String,

    val remoteUrl: String = "",
    val uploading: Boolean = false,
    val failed: Boolean = false,
)

class PublishDraft {

    val media = mutableStateListOf<DraftMedia>()

    private val _submitting = MutableStateFlow(false)
    val submitting: StateFlow<Boolean> = _submitting.asStateFlow()

    private val _error = MutableStateFlow("")
    val error: StateFlow<String> = _error.asStateFlow()

    fun setSubmitting(value: Boolean) {
        _submitting.value = value
    }

    fun setError(message: String) {
        _error.value = message
    }

    fun addMedia(items: List<DraftMedia>): Boolean {
        val images = imageCount + items.size
        if (images > MAX_IMAGE || items.any { !it.mimeType.startsWith("image/") }) return false
        media.addAll(items)
        return true
    }

    fun removeAt(index: Int) {
        if (media.size > 1 && index in media.indices) media.removeAt(index)
    }

    fun updateMedia(index: Int, transform: (DraftMedia) -> DraftMedia) {
        if (index in media.indices) media[index] = transform(media[index])
    }

    val hasMedia: Boolean get() = media.isNotEmpty()

    val imageCount: Int get() = media.size

    val hasPendingUpload: Boolean get() = media.any { it.uploading || it.failed || it.remoteUrl.isBlank() }

    fun remoteImageUrls(): List<String> = media.map { it.remoteUrl }
        .filter { it.isNotBlank() }

    fun reset() {
        media.clear()
        _submitting.value = false
        _error.value = ""
    }

    companion object {

        const val MAX_IMAGE = 9

        const val MAX_TITLE = 200
        const val MAX_CONTENT = 10_000

    }
}

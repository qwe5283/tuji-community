package com.xiaohongshu.app.feature.publish

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.xiaohongshu.app.core.publish.DraftMedia
import com.xiaohongshu.app.core.publish.PublishDraft
import com.xiaohongshu.app.di.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

internal const val CameraDeniedToast = "未授权相机，可从相册选择"

internal const val MediaReadFailedToast = "媒体读取失败，请重试"

internal class MediaAcquisition(

    val pickFromGallery: () -> Unit,

    val takePhoto: () -> Unit,

)

@Composable
internal fun rememberMediaAcquisition(
    onAcquired: (List<DraftMedia>) -> Unit,

    onFailure: (String) -> Unit,
): MediaAcquisition {
    val context = LocalContext.current
    val toasts = LocalAppContainer.current.toastController
    val scope = rememberCoroutineScope()

    var pendingCapture by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCapture
        pendingCapture = null
        if (success && file != null && file.length() > 0L) {
            onAcquired(
                listOf(
                    DraftMedia(
                        localPath = file.absolutePath,
                        mimeType = MIME_JPEG,
                    ),
                ),
            )
        }
    }

    fun launchCamera() {
        val file = runCatching { newCaptureFile(context) }.getOrNull()
        if (file == null) {
            onFailure(MediaReadFailedToast)
            return
        }
        pendingCapture = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        runCatching { cameraLauncher.launch(uri) }.onFailure {
            pendingCapture = null
            file.delete()
            onFailure("无法打开相机，请从相册选择")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchCamera() else {
            toasts.show(CameraDeniedToast)

        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(PublishDraft.MAX_IMAGE),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { copyToCacheDir(context, it) }
            }
            if (imported.isEmpty()) onFailure(MediaReadFailedToast) else onAcquired(imported)
        }
    }

    return MediaAcquisition(
        pickFromGallery = {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        takePhoto = {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED

            if (granted) launchCamera() else permissionLauncher.launch(Manifest.permission.CAMERA)
        },
    )
}

internal data class MediaAcceptance(

    val accepted: Int,

    val imageOverflow: Boolean,
)

internal fun PublishDraft.acceptImages(items: List<DraftMedia>): MediaAcceptance {
    val images = items
    val imageCapacity = (PublishDraft.MAX_IMAGE - imageCount).coerceAtLeast(0)

    val accepted = images.take(imageCapacity)
    if (accepted.isNotEmpty()) addMedia(accepted)

    return MediaAcceptance(
        accepted = accepted.size,
        imageOverflow = images.size > imageCapacity,
    )
}

private const val MIME_JPEG = "image/jpeg"
private const val CACHE_MEDIA_DIR = "publish"
private const val CACHE_CAPTURE_DIR = "captures"

private fun copyToCacheDir(context: Context, uri: Uri): DraftMedia? = runCatching {
    val mimeType = context.contentResolver.getType(uri) ?.takeIf { it.startsWith("image/") } ?: return null
    val target = File(
        mediaDir(context),
        "media_${UUID.randomUUID()}.${extensionOf(mimeType)}",
    )
    val copied = context.contentResolver.openInputStream(uri)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } != null
    if (!copied || target.length() <= 0L) {
        target.delete()
        null
    } else {
        DraftMedia(
            localPath = target.absolutePath,
            mimeType = mimeType,
        )
    }
}.getOrNull()

private fun newCaptureFile(context: Context): File {
    val dir = File(context.cacheDir, CACHE_CAPTURE_DIR).apply { mkdirs() }
    return File(dir, "IMG_${System.currentTimeMillis()}.jpg")
}

private fun mediaDir(context: Context): File =
    File(context.cacheDir, CACHE_MEDIA_DIR).apply { mkdirs() }

private fun extensionOf(mimeType: String): String = when {
    mimeType.contains("jpeg") || mimeType.contains("jpg") -> "jpg"
    mimeType.contains("png") -> "png"
    mimeType.contains("webp") -> "webp"
    mimeType.contains("gif") -> "gif"
    mimeType.contains("heic") || mimeType.contains("heif") -> "heic"
    else -> "bin"
}

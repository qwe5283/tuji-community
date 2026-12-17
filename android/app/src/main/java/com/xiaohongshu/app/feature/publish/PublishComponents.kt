package com.xiaohongshu.app.feature.publish

import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.publish.DraftMedia
import com.xiaohongshu.app.core.ui.XhsAsyncImage
import com.xiaohongshu.app.core.ui.XhsCharCounter
import com.xiaohongshu.app.core.ui.XhsChevronRight
import com.xiaohongshu.app.core.ui.XhsPlusGlyph
import com.xiaohongshu.app.core.ui.XhsSpinner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal val MediaThumbSize: Dp = Dimens.s32 * 3

private val AddTileBorderWidth: Dp = Dimens.hairline * 2

@Composable
internal fun MediaStrip(
    media: List<DraftMedia>,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    editable: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = Dimens.pagePadding),
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
    ) {
        media.forEachIndexed { index, item ->
            MediaThumb(
                item = item,
                onRemove = { onRemove(index) },
                editable = editable,
            )
        }
        if (editable) MediaAddTile(onClick = onAdd)
    }
}
@Composable
internal fun MediaThumb(
    item: DraftMedia,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    editable: Boolean = true,
    removable: Boolean = editable,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .size(MediaThumbSize)
            .clip(RoundedCornerShape(Dimens.radiusCard))
            .background(XhsColor.PlaceholderBg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        when {

            item.localPath.isBlank() && item.remoteUrl.isNotBlank() -> XhsAsyncImage(
                url = item.remoteUrl,
                modifier = Modifier.fillMaxSize(),
                targetWidthDp = MediaThumbSize,
                targetHeightDp = MediaThumbSize,
            )

            item.localPath.isNotBlank() -> LocalMediaThumb(
                path = item.localPath,
                size = MediaThumbSize,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (item.uploading || item.failed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(XhsColor.Scrim),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (item.uploading) {
                    XhsSpinner(size = Dimens.icon20, color = Color.White)
                    Spacer(modifier = Modifier.height(Dimens.s4))
                }
                Text(
                    text = if (item.uploading) "上传中" else "上传失败",
                    style = XhsType.captionSub,
                    color = Color.White,
                )
            }
        }

        if (editable && removable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(Dimens.minTouchTarget)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.icon20)
                        .clip(CircleShape)
                        .background(XhsColor.PageBadge),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "删除",
                        tint = Color.White,
                        modifier = Modifier.size(Dimens.icon12),
                    )
                }
            }
        }
    }
}

@Composable
internal fun MediaAddTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strokePx = with(LocalDensity.current) { AddTileBorderWidth.toPx() }
    val dashPx = with(LocalDensity.current) { Dimens.s8.toPx() }
    val radiusPx = with(LocalDensity.current) { Dimens.radiusCard.toPx() }
    Box(
        modifier = modifier
            .size(MediaThumbSize)
            .clip(RoundedCornerShape(Dimens.radiusCard))
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = XhsColor.Text3,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, dashPx)),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {

        XhsPlusGlyph(size = Dimens.icon24, color = XhsColor.Text2)
    }
}

@Composable
private fun LocalMediaThumb(
    path: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val targetPx = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path, targetPx) {
        value = withContext(Dispatchers.IO) { decodeLocal(path, targetPx) }
    }
    Box(modifier = modifier.background(XhsColor.PlaceholderBg), contentAlignment = Alignment.Center) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_image),
                contentDescription = null,
                tint = XhsColor.Text3,
                modifier = Modifier.fillMaxSize(0.42f),
            )
        }
    }
}

private fun decodeLocal(path: String, targetPx: Int): ImageBitmap? = runCatching {
    val source = ImageDecoder.createSource(File(path))
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val width = info.size.width
        val height = info.size.height
        val longest = maxOf(width, height).coerceAtLeast(1)
        if (targetPx > 0 && longest > targetPx) {
            val scale = targetPx.toFloat() / longest.toFloat()
            decoder.setTargetSize(
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
            )
        }
    }.asImageBitmap()
}.getOrNull()

@Composable
internal fun PublishField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = Dimens.minTouchTarget,
    maxLength: Int? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(minHeight)
            .clip(RoundedCornerShape(Dimens.radiusCard))
            .background(XhsColor.BgGray)
            .padding(horizontal = Dimens.s12, vertical = Dimens.s12),
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = XhsType.inputPlaceholder, color = XhsColor.Text3)
        }
        BasicTextField(
            value = value,
            onValueChange = { next ->
                onValueChange(if (maxLength != null) next.take(maxLength) else next)
            },
            textStyle = XhsType.body.copy(color = XhsColor.Text1),
            cursorBrush = SolidColor(XhsColor.Text1),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun PublishFieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = XhsType.meta, color = XhsColor.Text1, modifier = modifier)
}

@Composable
internal fun PublishCounter(current: Int, max: Int, modifier: Modifier = Modifier) {
    XhsCharCounter(current = current, max = max, modifier = modifier.fillMaxWidth())
}

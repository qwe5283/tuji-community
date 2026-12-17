package com.xiaohongshu.app.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType

@Composable
fun XhsPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    onBlockedClick: (() -> Unit)? = null,
    height: Dp = 44.dp,
    containerColor: Color = XhsColor.Text1,
    contentColor: Color = Color.White,

    fillWidth: Boolean = true,
) {
    val active = enabled && !loading
    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(if (active) containerColor else containerColor.copy(alpha = 0.45f))
            .clickable(
                enabled = active || onBlockedClick != null,
                onClick = { if (active) onClick() else if (!loading) onBlockedClick?.invoke() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (loading) (loadingText ?: text) else text,
            style = XhsType.buttonLabel,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun XhsFollowPill(
    followed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dimens.buttonFollow,
    minWidth: Dp = 64.dp,
    followFg: Color = Color.White,
    followBg: Color = XhsColor.Red,
    followedFg: Color = XhsColor.BtnGrayText,
    followedBg: Color = XhsColor.BtnGray,
    cornerRadius: Dp = Dimens.radiusPill,
    borderWidthPx: Float = 0f,
    followBorderColor: Color = XhsColor.Red,
    followedBorderColor: Color = XhsColor.BtnGray,
) {
    val container by animateColorAsState(
        targetValue = if (followed) followedBg else followBg,
        label = "followContainer",
    )
    val borderWidth = with(LocalDensity.current) { borderWidthPx.toDp() }
    val borderColor = if (followed) followedBorderColor else followBorderColor
    Box(
        modifier = modifier
            .height(height)
            .defaultMinSize(minWidth = minWidth)
            .clip(RoundedCornerShape(cornerRadius))
            .background(container)
            .then(
                if (borderWidthPx > 0f) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                },
            )

            .clickable(onClick = onToggle)
            .padding(horizontal = Dimens.s12),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (followed) "已关注" else "关注",
            style = XhsType.buttonLabelSmall,
            color = if (followed) followedFg else followFg,
        )
    }
}

@Composable
fun XhsFollowWideButton(
    followed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container by animateColorAsState(
        targetValue = if (followed) XhsColor.BtnGray else XhsColor.Red,
        label = "followWideContainer",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.buttonFollow + 4.dp)
            .clip(RoundedCornerShape(Dimens.radiusCommonBtn))
            .background(container)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (followed) "已关注" else "关注",
            style = XhsType.buttonLabel,
            color = if (followed) XhsColor.BtnGrayText else Color.White,
        )
    }
}

@Composable
fun XhsFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(Dimens.chipFilter)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(if (selected) XhsColor.Text1 else XhsColor.Bg)
            .border(
                width = 0.5.dp,
                color = if (selected) XhsColor.Text1 else XhsColor.Text3,
                shape = RoundedCornerShape(Dimens.radiusPill),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.s12),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = XhsType.meta,
            color = if (selected) Color.White else XhsColor.Text1,
        )
    }
}

@Composable
fun XhsTextChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = Dimens.chipHistory,
    backgroundColor: Color = XhsColor.BgGray,
    contentColor: Color = XhsColor.Text1,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.s16),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = XhsType.searchEntry, color = contentColor)
    }
}

@Composable
fun XhsCountBadge(
    count: Long,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.badgeMinWidth, minHeight = Dimens.badgeHeight)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(XhsColor.Red)
            .padding(horizontal = Dimens.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = com.xiaohongshu.app.core.util.Formatters.formatBadge(count),
            style = XhsType.s(10),
            color = XhsColor.OnBadge,
        )
    }
}

@Composable
fun XhsDotBadge(
    modifier: Modifier = Modifier,
    color: Color = XhsColor.Red,
) {
    Box(
        modifier = modifier
            .size(Dimens.unreadDot)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(color),
    )
}

@Composable
fun XhsCountText(
    count: Int,
    zeroLabel: String,
    modifier: Modifier = Modifier,
    color: Color = XhsColor.Text1,
) {
    Text(
        text = if (count > 0) com.xiaohongshu.app.core.util.Formatters.formatCount(count) else zeroLabel,
        style = XhsType.body,
        color = color,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun XhsInteractionAction(
    iconRes: Int,
    activeIconRes: Int = iconRes,
    active: Boolean,
    count: Int,
    zeroLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = Dimens.iconInteract,
    tint: Color = XhsColor.Text1,
    activeTint: Color = XhsColor.Red,
) {
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.s4),
    ) {
        Icon(
            painter = painterResource(if (active) activeIconRes else iconRes),
            contentDescription = null,
            tint = if (active) activeTint else tint,
            modifier = Modifier.size(iconSize),
        )
        XhsCountText(
            count = count,
            zeroLabel = zeroLabel,
            color = tint,
        )
    }
}

@Composable
fun XhsIconButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = XhsColor.Text1,
    iconSize: Dp = Dimens.icon24,
    minTouchTarget: Dp = Dimens.minTouchTarget,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = minTouchTarget, minHeight = minTouchTarget)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun XhsTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = XhsColor.Text1,
) {
    Text(
        text = text,
        style = XhsType.s(17),
        color = if (enabled) color else XhsColor.Text3,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Dimens.s8, vertical = 6.dp),
    )
}

@Composable
fun XhsPublishButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Box(
        modifier = modifier
            .height(Dimens.compactButtonHeight)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(if (enabled && !loading) XhsColor.Red else XhsColor.Red.copy(alpha = 0.45f))
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (loading) "发布中..." else "发布",
            style = XhsType.buttonLabelSmall,
            color = Color.White,
        )
    }
}

@Composable
fun XhsCharCounter(
    current: Int,
    max: Int,
    modifier: Modifier = Modifier,
    remaining: Boolean = false,
) {
    Text(
        text = if (remaining) "剩余 ${(max - current).coerceAtLeast(0)} / $max" else "$current/$max",
        style = XhsType.s(12),
        color = if (current > max) XhsColor.Error else XhsColor.Text2,
        modifier = modifier,
        textAlign = TextAlign.End,
    )
}

@Composable
fun XhsDivider(
    modifier: Modifier = Modifier,
    color: Color = XhsColor.Divider,
    thickness: Dp = Dimens.hairline,
) {
    Box(modifier = modifier.fillMaxWidth().height(thickness).background(color))
}

@Composable
fun XhsVerticalDivider(
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    color: Color = XhsColor.Divider,
) {
    Box(modifier = modifier.width(Dimens.hairline).height(height).background(color))
}

object XhsPaddings {
    val page = PaddingValues(horizontal = Dimens.pagePadding)
    val pageVertical = PaddingValues(vertical = Dimens.pagePadding)
    val all = PaddingValues(Dimens.pagePadding)
    val none = PaddingValues(0.dp)
}

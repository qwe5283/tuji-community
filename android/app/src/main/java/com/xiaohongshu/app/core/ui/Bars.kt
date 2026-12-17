package com.xiaohongshu.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType

@Composable
fun XhsTopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    contentColor: Color = XhsColor.Text1,
    backgroundColor: Color = XhsColor.Bg,
    transparent: Boolean = false,
    showDivider: Boolean = false,
    height: Dp = Dimens.topBar,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,

    center: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (transparent) Color.Transparent else backgroundColor),
    ) {
        Spacer(modifier = Modifier.statusBarsPadding())
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {

            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = Dimens.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when {
                    navigationIcon != null -> navigationIcon()
                    onBack != null -> XhsIconButton(
                        iconRes = R.drawable.ic_chevron_left,
                        onClick = onBack,
                        tint = contentColor,
                        contentDescription = "返回",
                    )
                }
            }

            if (center != null) {
                Box(modifier = Modifier.align(Alignment.Center)) { center() }
            } else if (title != null) {
                Text(
                    text = title,
                    style = XhsType.pageTitle,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 64.dp),
                )
            }

            if (actions != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = Dimens.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            }
        }
        if (showDivider) {
            XhsDivider()
        }
    }
}

@Composable
fun XhsBottomTabBar(
    selectedIndex: Int,
    unreadCount: Long,
    onSelect: (Int) -> Unit,
    onPublish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.bottomBar)
                .background(XhsColor.Bg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomTabItem(
                index = 0,
                label = "首页",
                selected = selectedIndex == 0,
                onSelect = onSelect,
                modifier = Modifier.weight(1f),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(Dimens.plusButtonWidth)
                        .height(Dimens.plusButtonHeight)
                        .clip(RoundedCornerShape(Dimens.plusButtonRadius))
                        .background(XhsColor.Red)
                        .clickable(onClick = onPublish),
                    contentAlignment = Alignment.Center,
                ) {
                    XhsPlusGlyph(
                        size = 22.dp,
                        color = Color.White,
                    )
                }
            }

            BottomTabItem(
                index = 3,
                label = "消息",
                selected = selectedIndex == 3,
                onSelect = onSelect,
                badgeCount = unreadCount,
                modifier = Modifier.weight(1f),
            )

            BottomTabItem(
                index = 4,
                label = "我",
                selected = selectedIndex == 4,
                onSelect = onSelect,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .background(XhsColor.Bg)
                .navigationBarsPadding(),
        )
    }
}

@Composable
private fun BottomTabItem(
    index: Int,
    label: String,
    selected: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Long = 0,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.bottomBar)
            .clickable { onSelect(index) },
        contentAlignment = Alignment.Center,
    ) {

        Box {
            Text(
                text = label,
                style = XhsType.bottomTabSelected,
                color = Color.Transparent,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
            Text(
                text = label,
                style = if (selected) XhsType.bottomTabSelected else XhsType.bottomTabUnselected,
                color = if (selected) XhsColor.Text1 else XhsColor.Text2,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center),
            )
            if (badgeCount > 0) {
                XhsCountBadge(
                    count = badgeCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = Dimens.s4, y = (-6).dp),
                )
            }
        }
    }
}

@Composable
fun XhsChevronDown(
    modifier: Modifier = Modifier,
    size: Dp = Dimens.icon16,
    tint: Color = XhsColor.Text1,
) {
    Icon(
        painter = painterResource(R.drawable.ic_chevron_left),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size).rotate(-90f),
    )
}

@Composable
fun XhsChevronRight(
    modifier: Modifier = Modifier,
    size: Dp = Dimens.icon16,
    tint: Color = XhsColor.Text3,
) {
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

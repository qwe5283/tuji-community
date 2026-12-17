package com.xiaohongshu.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.ui.XhsAvatar
import com.xiaohongshu.app.core.ui.XhsChevronRight
import com.xiaohongshu.app.core.ui.XhsDivider
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.domain.model.UserBrief

@Composable
internal fun HomeTopBar(
    tab: HomeTab,
    onTabSelect: (HomeTab) -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    divider: Boolean = true,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(XhsColor.Bg),
    ) {
        Spacer(modifier = Modifier.statusBarsPadding())
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.topBar),
        ) {

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UnderlineLabel(
                    text = "关注",
                    textStyle = if (tab == HomeTab.FOLLOWING) XhsType.topBarTabSelected else XhsType.topBarTabUnselected,
                    contentColor = if (tab == HomeTab.FOLLOWING) XhsColor.Text1 else XhsColor.Text2,
                    underlineColor = if (tab == HomeTab.FOLLOWING) XhsColor.Red else Color.Transparent,
                    onClick = { onTabSelect(HomeTab.FOLLOWING) },
                    hitAreaPadding = PaddingValues(end = Dimens.s24 / 2),
                )
                UnderlineLabel(
                    text = "发现",
                    textStyle = if (tab == HomeTab.DISCOVER) XhsType.topBarTabSelected else XhsType.topBarTabUnselected,
                    contentColor = if (tab == HomeTab.DISCOVER) XhsColor.Text1 else XhsColor.Text2,
                    underlineColor = if (tab == HomeTab.DISCOVER) XhsColor.Red else Color.Transparent,
                    onClick = { onTabSelect(HomeTab.DISCOVER) },
                    hitAreaPadding = PaddingValues(start = Dimens.s24 / 2),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = Dimens.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                XhsIconButton(
                    iconRes = R.drawable.ic_search,
                    onClick = onSearchClick,
                    contentDescription = "搜索",
                )
            }
        }
        if (divider) XhsDivider()
    }
}

@Composable
internal fun FollowingAuthorBar(
    followingAuthors: List<UserBrief>,
    onAuthorClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().background(XhsColor.Bg),
        contentPadding = PaddingValues(horizontal = Dimens.pagePadding, vertical = Dimens.s12),
        horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
    ) {
        items(followingAuthors, key = { it.id }) { author ->
            Column(
                modifier = Modifier
                    .width(Dimens.followingAuthorItemWidth)
                    .clickable { onAuthorClick(author.id) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.s8),
            ) {
                XhsAvatar(url = author.avatar, size = Dimens.avatarFollowingAuthor)
                Text(
                    text = author.nickname.ifBlank { "用户${author.id}" },
                    style = XhsType.followingAuthorNickname,
                    color = XhsColor.Text1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun GuestLoginBar(
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(HomeGuestBarHeight)
            .clip(RoundedCornerShape(Dimens.s8))
            .background(XhsColor.Dark)

            .clickable(onClick = onLogin)
            .padding(start = Dimens.s12, end = Dimens.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
    ) {
        Text(
            text = "🔒 登录后体验更多功能",
            style = XhsType.body,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .height(Dimens.buttonFollow)
                .clip(RoundedCornerShape(Dimens.radiusPill))
                .clickable(onClick = onLogin)
                .padding(horizontal = Dimens.s12),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "去登录", style = XhsType.body, color = XhsColor.Red)
        }
    }
}

@Composable
private fun UnderlineLabel(
    text: String,
    textStyle: TextStyle,
    contentColor: Color,
    underlineColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hitAreaPadding: PaddingValues = PaddingValues(0.dp),
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .clickable(onClick = onClick)
            .padding(hitAreaPadding)
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.drawBehind {
                val underlineHeight = TabUnderlineHeight.toPx()
                val underlineWidth = Dimens.topBarTabUnderlineWidth.toPx()
                drawRoundRect(
                    color = underlineColor,
                    topLeft = Offset(
                        x = (size.width - underlineWidth) / 2f,
                        y = size.height + TabUnderlineGap.toPx()
                    ),
                    size = Size(width = underlineWidth, height = underlineHeight),
                    cornerRadius = CornerRadius(underlineHeight / 2f) // 高度一半 = 完美体育场形
                )
            },
        )
    }
}

internal val HomeGuestBarHeight = 40.dp

internal val HomeGuestBarReserved = HomeGuestBarHeight + Dimens.s16

private val TabUnderlineHeight = 2.dp
private val TabUnderlineGap = Dimens.s4

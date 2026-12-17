package com.xiaohongshu.app.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.ui.XhsAvatar
import com.xiaohongshu.app.core.ui.XhsFollowPill
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.core.ui.XhsTextChip
import com.xiaohongshu.app.core.ui.XhsVerticalDivider
import com.xiaohongshu.app.core.util.Formatters
import com.xiaohongshu.app.domain.model.UserBrief

private const val SearchPlaceholder = "搜索你感兴趣的内容"

enum class SearchResultFilter(val label: String) {
    ALL("全部"),
    USER("用户"),
}

@Composable
internal fun SearchInputRow(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    filter: SearchResultFilter? = null,
    onFilterSelect: (SearchResultFilter) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SearchRowHeight)
                .padding(end = Dimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
        ) {
            XhsIconButton(
                iconRes = R.drawable.ic_chevron_left,
                onClick = onBack,
                iconSize = SearchBackIconSize,
                contentDescription = "返回",
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(Dimens.inputSearch)
                    .clip(RoundedCornerShape(Dimens.radiusSearchBar))
                    .background(XhsColor.BgGray)
                    .padding(start = Dimens.s12, end = Dimens.s8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = SearchPlaceholder,
                            style = XhsType.searchEntry,
                            color = XhsColor.Text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = XhsType.searchEntry.copy(color = XhsColor.Text1),
                        cursorBrush = SolidColor(XhsColor.Text1),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    )
                }

                XhsVerticalDivider(height = Dimens.s16)

                Box(
                    modifier = Modifier
                        .width(SearchSubmitWidth)
                        .height(Dimens.inputSearch)
                        .clip(RoundedCornerShape(Dimens.radiusPill))
                        .clickable(onClick = onSubmit),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "搜索", style = XhsType.searchEntry, color = XhsColor.Text1)
                }
            }

        }

        if (filter != null) {
            ResultFilterRow(
                selected = filter,
                onSelect = onFilterSelect,
            )
        }
    }
}

@Composable
private fun ResultFilterRow(
    selected: SearchResultFilter,
    onSelect: (SearchResultFilter) -> Unit,
    modifier: Modifier = Modifier.padding(bottom = Dimens.s4),
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.channelBar)
            .padding(start = Dimens.s8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.s12),
    ) {
        SearchResultFilter.entries.forEach { option ->
            val isSelected = option == selected
            UnderlineLabel(
                text = option.label,
                textStyle = if (isSelected) XhsType.tabSelected else XhsType.tabUnselected,
                contentColor = if (isSelected) XhsColor.Text1 else XhsColor.Text2,
                underlineColor = if (isSelected) XhsColor.Red else Color.Transparent,
                onClick = { onSelect(option) },
            )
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
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .clickable(onClick = onClick),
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
                        y = size.height + TabUnderlineGap.toPx(),
                    ),
                    size = Size(width = underlineWidth, height = underlineHeight),
                    cornerRadius = CornerRadius(underlineHeight / 2f), // 高度一半 = 完美体育场形
                )
            },
        )
    }
}

@Composable
internal fun SearchUserRow(
    user: UserBrief,
    followed: Boolean,
    showFollow: Boolean,
    onRowClick: () -> Unit,
    onFollowToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(XhsColor.Bg)
            .clickable(onClick = onRowClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.pagePadding, vertical = Dimens.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XhsAvatar(url = user.avatar, size = Dimens.avatarConversation)

            Spacer(modifier = Modifier.width(Dimens.s12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.nickname,
                    style = XhsType.listTitle,
                    color = XhsColor.Text1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (user.followersCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "粉丝 ${Formatters.formatStatCount(user.followersCount)}",
                        style = XhsType.cardFooter,
                        color = XhsColor.Text2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "图记号：${user.displayRedId}",
                    style = XhsType.cardFooter,
                    color = XhsColor.Text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (showFollow) {
                Spacer(modifier = Modifier.width(Dimens.s12))
                FollowPillSlot(followed = followed, onToggle = onFollowToggle)
            }
        }

    }
}

@Composable
private fun FollowPillSlot(
    followed: Boolean,
    onToggle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {

        XhsFollowPill(
            followed = followed,
            onToggle = onToggle,
            followFg = XhsColor.Red,
            followBg = Color.Transparent,
            followedBg = Color.Transparent,
            borderWidthPx = 2f,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchHistorySection(
    history: List<String>,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (history.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "历史记录",
                style = XhsType.sectionTitle,
                color = XhsColor.Text1,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )

            XhsIconButton(
                iconRes = R.drawable.ic_delete,
                onClick = onClear,
                iconSize = Dimens.icon20,
                tint = XhsColor.Text2,
                contentDescription = "清空历史记录",
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.s8),
            verticalArrangement = Arrangement.spacedBy(Dimens.s8),
        ) {
            history.forEach { keyword ->
                XhsTextChip(text = keyword, onClick = { onPick(keyword) })
            }
        }
    }
}

@Composable
internal fun HotKeywordSection(
    keywords: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (keywords.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "猜你想搜",
            style = XhsType.sectionTitle,
            color = XhsColor.Text1,
            maxLines = 1,
            modifier = Modifier.padding(top = Dimens.s24, bottom = Dimens.s16),
        )

        Column(verticalArrangement = Arrangement.spacedBy(HotKeywordRowGap)) {
            keywords.chunked(2).forEach { rowKeywords ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowKeywords.forEach { keyword ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(HotKeywordRowHeight)
                                .clickable { onPick(keyword) },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = keyword,
                                style = XhsType.searchEntry,
                                color = XhsColor.Text1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (rowKeywords.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun StaggeredLoadMoreEffect(
    gridState: LazyStaggeredGridState,
    enabled: Boolean,
    onLoadMore: () -> Unit,
) {
    val nearBottom by remember(gridState) {
        derivedStateOf {
            val layout = gridState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index
                ?: return@derivedStateOf false
            lastVisible >= layout.totalItemsCount - 1 - PRELOAD_ITEM_COUNT
        }
    }

    LaunchedEffect(nearBottom, enabled) {
        if (enabled && nearBottom) onLoadMore()
    }
}

private const val PRELOAD_ITEM_COUNT = 6

private val SearchRowHeight = 52.dp
private val SearchBackIconSize = 22.dp
private val SearchSubmitWidth = 42.dp
private val HotKeywordRowHeight = 22.dp
private val HotKeywordRowGap = Dimens.s16

private val TabUnderlineHeight = 2.dp
private val TabUnderlineGap = Dimens.s4

package com.xiaohongshu.app.feature.message

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.Waterfall
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.net.onFailure
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.ui.XhsAvatar
import com.xiaohongshu.app.core.ui.XhsConfirmSheet
import com.xiaohongshu.app.core.ui.XhsCountBadge
import com.xiaohongshu.app.core.ui.XhsDivider
import com.xiaohongshu.app.core.ui.XhsDotBadge
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.core.ui.XhsInlineLoading
import com.xiaohongshu.app.core.ui.XhsTopBar
import com.xiaohongshu.app.core.util.Formatters
import com.xiaohongshu.app.data.dto.NotificationCategory
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.domain.model.Conversation
import com.xiaohongshu.app.domain.model.UnreadCounts
import com.xiaohongshu.app.navigation.AppNavigator
import kotlinx.coroutines.launch

@Composable
fun MessageRoute(
    navigator: AppNavigator,
    onMarkAllReadRequest: () -> Unit,
) {
    val container = LocalAppContainer.current
    val unread by container.unreadCountCenter.counts.collectAsStateWithLifecycle()
    val vm: ConversationsViewModel = appViewModel {
        ConversationsViewModel(
            repository = it.chatRepository,
            realtime = it.realtimeConnection,
            session = it.sessionManager,
            toasts = it.toastController,
        )
    }
    val conversations by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.refresh()
        container.unreadCountCenter.refresh()
    }

    MessageScreen(
        counts = unread,
        conversations = conversations.items,
        conversationsLoading = conversations.loading,
        onEntryClick = navigator::toNotifications,
        onChatClick = { conversation ->
            navigator.toChat(
                conversationId = conversation.id,
                peerId = conversation.peerId,
                peerNickname = conversation.peerNickname,
                peerAvatar = conversation.peerAvatar,
            )
        },
        onPeerClick = { conversation -> navigator.toUserProfile(conversation.peerId) },

        onMarkAllReadClick = onMarkAllReadRequest,
    )
}

@Composable
fun MarkAllReadSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()

    XhsConfirmSheet(
        visible = visible,
        onConfirm = {

            container.unreadCountCenter.clearAll()
            scope.launch {
                container.notificationRepository.markAllRead(null)
                    .onFailure { container.toastController.show(it.userMessage()) }
            }
        },
        onDismiss = onDismiss,
        message = "确认将全部消息标记为已读吗？",
        confirmText = "一键已读",
        cancelText = "取消",
    )
}

@Composable
private fun MessageScreen(
    counts: UnreadCounts,
    conversations: List<Conversation>,
    conversationsLoading: Boolean,
    onEntryClick: (NotificationCategory) -> Unit,
    onChatClick: (Conversation) -> Unit,
    onPeerClick: (Conversation) -> Unit,
    onMarkAllReadClick: () -> Unit,
) {

    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val entryWidth = Waterfall.entryCardWidth(screenWidthDp).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XhsColor.Bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
        XhsTopBar(
            title = "消息",
            actions = {

                XhsIconButton(
                    iconRes = R.drawable.ic_broom,
                    onClick = onMarkAllReadClick,
                    contentDescription = "一键已读",
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.entryRegionHeight)
                .padding(horizontal = Dimens.pagePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EntryColumn(
                label = "赞和收藏",
                badgeCount = counts.likeCollect,
                width = entryWidth,
                onClick = { onEntryClick(NotificationCategory.LIKE_COLLECT) },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_heart),
                    contentDescription = null,
                    tint = XhsColor.Text1,
                    modifier = Modifier.size(Dimens.icon24),
                )
            }

            EntryColumn(
                label = "评论和@",
                badgeCount = counts.comment,
                width = entryWidth,
                onClick = { onEntryClick(NotificationCategory.COMMENT) },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_comment),
                    contentDescription = null,
                    tint = XhsColor.Text1,
                    modifier = Modifier.size(Dimens.icon24),
                )
            }

            EntryColumn(
                label = "新增关注",
                badgeCount = counts.follow,
                width = entryWidth,
                onClick = { onEntryClick(NotificationCategory.FOLLOW) },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_user),
                    contentDescription = null,
                    tint = XhsColor.Text1,
                    modifier = Modifier.size(Dimens.icon24),
                )
            }
        }

        LazyColumn(modifier = Modifier.fillMaxWidth()) {

            items(
                items = conversations,
                key = { "chat-${it.id}" },
            ) { conversation ->
                ConversationRow(
                    title = conversation.peerDisplayName,
                    preview = conversation.lastMessage,
                    timeText = Formatters.formatConversationTime(conversation.lastTime),
                    unread = conversation.unread > 0,
                    avatarUrl = conversation.peerAvatar,
                    onClick = { onChatClick(conversation) },
                    onAvatarClick = { onPeerClick(conversation) },
                )
            }

            if (!conversationsLoading && conversations.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "暂无私信，可从用户主页发起聊天",
                        style = XhsType.meta,
                        color = XhsColor.Text2,
                        modifier = Modifier.padding(Dimens.s16),
                    )
                }
            }
            if (conversationsLoading && conversations.isEmpty()) {
                item(key = "loading") {
                    XhsInlineLoading(modifier = Modifier.padding(vertical = Dimens.s16))
                }
            }
        }
        }
    }
}

@Composable
private fun EntryColumn(
    label: String,
    badgeCount: Long,
    width: Dp,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(Dimens.entryCardHeight)
            .clip(RoundedCornerShape(Dimens.radiusCard))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(Dimens.entryIconBox)
                        .clip(RoundedCornerShape(Dimens.entryIconRadius))

                        .background(XhsColor.BgGray),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
                XhsCountBadge(
                    count = badgeCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = Dimens.s4, y = -Dimens.s4),
                )
            }

            Spacer(modifier = Modifier.height(Dimens.s12))
            Text(
                text = label,
                style = XhsType.meta,
                color = XhsColor.Text1,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConversationRow(
    title: String,
    preview: String,
    timeText: String,
    unread: Boolean,
    avatarUrl: String?,
    onClick: () -> Unit,
    onAvatarClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.rowConversation)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.pagePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Dimens.avatarConversation)
                .clip(RoundedCornerShape(Dimens.radiusCard))
                .then(
                    if (onAvatarClick != null) {
                        Modifier.clickable(onClick = onAvatarClick)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (avatarUrl.isNullOrBlank()) {
                Text(text = title.take(1), style = XhsType.meta, color = XhsColor.Text2)
            } else {
                XhsAvatar(url = avatarUrl, size = Dimens.avatarConversation, borderWidthPx = 0f)
            }
        }

        Spacer(modifier = Modifier.width(Dimens.s12))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = XhsType.listTitle,
                color = XhsColor.Text1,
                maxLines = 1,
            )
            Text(
                text = preview,
                style = XhsType.meta,
                color = XhsColor.Text2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(Dimens.s8))

        Column(horizontalAlignment = Alignment.End) {
            Text(text = timeText, style = XhsType.captionSub, color = XhsColor.Text2)

            if (unread) {
                XhsDotBadge()
            }
        }
    }
}

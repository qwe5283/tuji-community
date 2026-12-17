package com.xiaohongshu.app.feature.message

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.list.PagedList
import com.xiaohongshu.app.core.list.PagedListEffect
import com.xiaohongshu.app.core.ui.XhsListFooter
import com.xiaohongshu.app.core.ui.XhsListStateHost
import com.xiaohongshu.app.core.ui.XhsOverlayInputBar
import com.xiaohongshu.app.core.ui.XhsTopBar
import com.xiaohongshu.app.data.dto.NotificationCategory
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.domain.model.NotificationItem
import com.xiaohongshu.app.navigation.AppNavigator

/** 返回消息页时，将当前分类标记为已读。进入详情或个人主页不会触发。 */
@Composable
fun NotificationListRoute(
    navigator: AppNavigator,
    category: NotificationCategory,
) {
    val container = LocalAppContainer.current
    // 一个分类一份 VM：分类是路由参数，换分类应换一份分页态
    val vm: NotificationListViewModel = appViewModel(key = "notifications-${category.value}") {
        NotificationListViewModel(
            category = category,
            repository = it.notificationRepository,
            comments = it.commentRepository,
            interactions = it.interactionStore,
            unreadCounts = it.unreadCountCenter,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val gate = container.loginGate

    // pop 时自动全标已读（两条路径共用：顶栏返回 + 系统返回/手势）。
    // 注意放在 Screen 之外：XhsOverlayInputBar 的 BackHandler 在内层、优先级更高，
    // 遮罩打开时返回先关遮罩，不会误触发「返回 + 全标已读」。
    val exit: () -> Unit = {
        vm.markAllRead()
        navigator.back()
    }
    BackHandler(onBack = exit)

    NotificationListScreen(
        state = state,
        paged = vm.paged,
        onBack = exit,
        onRowClick = { item ->
            // 顺序固定：**先标已读**（本地乐观置已读 + 角标 -1，再发请求），**再**跳转
            vm.onRowClick(item)
            // 跳转目标按分类分流：的关注类通知没有笔记可去（type=6 无 postId），
            // 整行与头像同去 （线框图 g4「点击头像/条目 → 对方主页」）；
            // 用 `postId > 0` 兜底，避免脏数据把用户带进不存在的笔记页
            when {
                category == NotificationCategory.FOLLOW && item.senderId > 0 ->
                    navigator.toUserProfile(item.senderId)
                item.postId > 0 -> navigator.toNoteDetail(item.postId)
            }
        },
        onAvatarClick = { item -> navigator.toUserProfile(item.senderId) },
        // 的「回复」是写操作，与 ♡ / 回关一样过登录拦截
        onReplyClick = { item ->
            if (!gate.runOrDefer { vm.openReply(item) }) navigator.toLogin()
        },
        onReplySend = { text ->
            if (!gate.runOrDefer { vm.sendReply(text) }) navigator.toLogin()
        },
        onReplyDismiss = vm::dismissReply,
        onCommentLike = { item ->
            if (!gate.runOrDefer { vm.toggleCommentLike(item) }) navigator.toLogin()
        },
        onFollowBack = { item ->
            if (!gate.runOrDefer { vm.toggleFollowBack(item) }) navigator.toLogin()
        },
        onRetry = vm::retry,
    )
}

/** 无状态内容层：状态全部来自 [NotificationListUiState]。 */
@Composable
private fun NotificationListScreen(
    state: NotificationListUiState,
    paged: PagedList<NotificationItem>,
    onBack: () -> Unit,
    onRowClick: (NotificationItem) -> Unit,
    onAvatarClick: (NotificationItem) -> Unit,
    onReplyClick: (NotificationItem) -> Unit,
    onReplySend: (String) -> Unit,
    onReplyDismiss: () -> Unit,
    onCommentLike: (NotificationItem) -> Unit,
    onFollowBack: (NotificationItem) -> Unit,
    onRetry: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(XhsColor.Bg),
        ) {
            XhsTopBar(
                title = categoryTitle(state.category),
                onBack = onBack,
            )

            Box(modifier = Modifier.weight(1f)) {
                val listState = rememberLazyListState()
                // 每页 20 / 距底预加载 / 追加失败不清空（core/list 统一实现）
                PagedListEffect(paged, listState, state.page)

                XhsListStateHost(
                    state = state.page,
                    onRetry = onRetry,

                    emptyText = "暂无消息",
                    emptyPainter = painterResource(R.drawable.ic_no_msg),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(items = state.page.items, key = { it.id }) { item ->
                            NotificationRow(
                                item = item,
                                category = state.category,
                                followed = item.senderId in state.followedSenders,
                                commentLiked = item.commentId in state.likedCommentIds,
                                onRowClick = { onRowClick(item) },
                                onAvatarClick = { onAvatarClick(item) },
                                onReplyClick = { onReplyClick(item) },
                                onCommentLike = { onCommentLike(item) },
                                onFollowBack = { onFollowBack(item) },
                            )
                        }
                        item { XhsListFooter(state = state.page) }
                    }
                }
            }
        }

        // 遮罩式回复输入（同款）：点遮罩 / 系统返回 / 收起键盘取消；失败回填已输入内容
        XhsOverlayInputBar(
            visible = state.replyOverlay.isOpen,
            placeholder = state.replyOverlay.placeholder,
            initialText = state.replyOverlay.initialText,
            onSend = onReplySend,
            onDismiss = onReplyDismiss,
            sendDisabledOverride = state.replyOverlay.sending,
            dismissOnKeyboardHide = true,
        )
    }
}


private fun categoryTitle(category: NotificationCategory): String = when (category) {
    NotificationCategory.LIKE_COLLECT -> "收到的赞和收藏"
    NotificationCategory.COMMENT -> "收到的评论和@"
    NotificationCategory.FOLLOW -> "新增关注"
}

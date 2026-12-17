package com.xiaohongshu.app.feature.detail

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xiaohongshu.app.core.ui.XhsConfirmSheet
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.navigation.AppNavigator
import kotlinx.coroutines.launch

@Composable
fun NoteDetailRoute(
    navigator: AppNavigator,
    postId: Long,
) {
    val container = LocalAppContainer.current
    val vm: NoteDetailViewModel = appViewModel {
        NoteDetailViewModel(
            postId = postId,
            postRepository = it.postRepository,
            commentRepository = it.commentRepository,
            followRepository = it.followRepository,
            interactionStore = it.interactionStore,
            sessionManager = it.sessionManager,
            toasts = it.toastController,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val session by container.sessionManager.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val gate = container.loginGate

    var confirm by remember(postId) { mutableStateOf(false) }
    NoteDetailScreen(
        onDelete = { confirm = true },
        state = state,
        myAvatar = session.user.avatar,
        listState = listState,
        onBack = navigator::back,
        onRetry = vm::retry,
        onAuthorClick = navigator::toUserProfile,

        onFollowClick = { if (!gate.runOrDefer { vm.toggleFollow() }) navigator.toLogin() },

        onLikeClick = { if (!gate.runOrDefer { vm.toggleLike() }) navigator.toLogin() },
        onCollectClick = { if (!gate.runOrDefer { vm.toggleCollect() }) navigator.toLogin() },
        onCommentCountClick = {

            scope.launch { listState.animateScrollToItem(COMMENT_HEADER_INDEX) }
        },
        onCommentLike = { id -> if (!gate.runOrDefer { vm.toggleCommentLike(id) }) navigator.toLogin() },

        onReplyClick = { parent, target ->
            if (!gate.runOrDefer { vm.openReplyInput(parent, target) }) navigator.toLogin()
        },
        onExpandGroup = vm::expandReplies,

        onComposeStart = { if (!gate.runOrDefer { vm.openCommentInput() }) navigator.toLogin() },
        onOverlayDismiss = vm::dismissOverlay,
        onOverlaySend = vm::sendOverlay,
        onLoadMore = vm::loadMoreComments,
        onRetryComments = vm::retryComments,
    )
    XhsConfirmSheet(
        visible = confirm,
        message = "确定删除这篇笔记吗？删除后无法恢复。",
        confirmText = "删除",
        onDismiss = { confirm = false },
        onConfirm = {
            confirm = false
            vm.deleteOwnNote(navigator::back)
        },
    )
}

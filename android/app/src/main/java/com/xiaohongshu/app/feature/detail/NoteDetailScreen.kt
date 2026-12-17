package com.xiaohongshu.app.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.list.rememberNearBottom
import com.xiaohongshu.app.core.ui.XhsAsyncImage
import com.xiaohongshu.app.core.ui.XhsAvatar
import com.xiaohongshu.app.core.ui.XhsDivider
import com.xiaohongshu.app.core.ui.XhsEmptyState
import com.xiaohongshu.app.core.ui.XhsFollowPill
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.core.ui.XhsInlineLoading
import com.xiaohongshu.app.core.ui.XhsInteractionAction
import com.xiaohongshu.app.core.ui.XhsListFooter
import com.xiaohongshu.app.core.ui.XhsOverlayInputBar
import com.xiaohongshu.app.core.ui.XhsRetryPill
import com.xiaohongshu.app.core.ui.XhsSkeletonBar
import com.xiaohongshu.app.core.ui.XhsSpinner
import com.xiaohongshu.app.core.util.Formatters
import com.xiaohongshu.app.domain.model.Comment
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.NoteImage
import com.xiaohongshu.app.domain.model.ReplyGroupState

private val PageBadgeInset = 13.dp

internal const val COMMENT_HEADER_INDEX = 2

@Composable
internal fun NoteDetailScreen(
    state: NoteDetailUiState,
    myAvatar: String,
    listState: LazyListState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onAuthorClick: (Long) -> Unit,
    onFollowClick: () -> Unit,
    onDelete: () -> Unit,
    onLikeClick: () -> Unit,
    onCollectClick: () -> Unit,
    onCommentCountClick: () -> Unit,
    onCommentLike: (Long) -> Unit,
    onReplyClick: (Comment, Comment) -> Unit,
    onExpandGroup: (Comment) -> Unit,
    onComposeStart: () -> Unit,
    onOverlayDismiss: () -> Unit,
    onOverlaySend: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetryComments: () -> Unit,
) {

    val nearBottom = rememberNearBottom(listState)
    LaunchedEffect(nearBottom, state.comments.endReached, state.comments.items.size) {
        if (nearBottom) onLoadMore()
    }

    val inputPlaceholder = rememberInputPlaceholder(null)

    Box(modifier = Modifier.fillMaxSize().background(XhsColor.Bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()

                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {

        NoteTopBar(
            note = state.note,
            followed = state.followed,
            isSelf = state.isSelf,
            onBack = onBack,
            onAuthorClick = onAuthorClick,
            onFollowClick = onFollowClick,
            onDelete = onDelete,
        )

        when {

            state.loading -> NoteLoadingContent()

            state.note == null -> XhsEmptyState(
                text = NoteTexts.LoadFailed,
                painter = painterResource(R.drawable.ic_no_network),
                action = { XhsRetryPill(onRetry = onRetry) },
            )

            else -> {
                val note = state.note
                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        item(key = "media") {
                            NoteMedia(images = note.detailImages, ratio = note.coverRatio)
                        }

                        item(key = "body") {
                            NoteBody(note = note, modifier = Modifier.padding(horizontal = DetailContentPadding))
                        }

                        item(key = "comments-header") {
                            Column(modifier = Modifier.padding(horizontal = DetailContentPadding)) {
                                XhsDivider()
                                CommentsHeader(count = state.commentTotal)
                            }
                        }

                        item(key = "comments-input") {
                            InlineCommentInputRow(
                                myAvatar = myAvatar,
                                placeholder = inputPlaceholder,
                                onComposeStart = onComposeStart,
                            )
                        }

                        when {

                            state.comments.loading && !state.comments.hasContent ->
                                item(key = "comments-loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillParentMaxHeight(0.24f),
                                        contentAlignment = Alignment.Center,
                                    ) { XhsInlineLoading() }
                                }

                            state.comments.error != null && !state.comments.hasContent ->
                                item(key = "comments-error") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillParentMaxHeight(0.4f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        XhsEmptyState(
                                            text = NoteTexts.ListFailed,
                                            painter = painterResource(R.drawable.ic_no_network),
                                            action = { XhsRetryPill(onRetry = onRetryComments) },
                                        )
                                    }
                                }

                            state.comments.isEmpty ->
                                item(key = "comments-empty") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillParentMaxHeight(0.3f),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        XhsEmptyState(text = NoteTexts.CommentsEmpty)
                                    }
                                }

                            else -> {
                                items(items = state.comments.items, key = { it.id }) { comment ->
                                    CommentThread(
                                        comment = comment,
                                        group = state.replyGroups[comment.id]
                                            ?: ReplyGroupState(total = comment.replyCount),
                                        authorId = note.authorId,
                                        onAvatarClick = onAuthorClick,
                                        onLikeClick = onCommentLike,
                                        onReplyClick = onReplyClick,
                                        onExpandClick = onExpandGroup,
                                    )
                                }

                                item(key = "comments-footer") {
                                    XhsListFooter(state = state.comments.asPagedState())
                                }
                            }
                        }
                    }
                }

                NoteBottomBar(
                    note = note,
                    commentTotal = state.commentTotal,
                    placeholder = inputPlaceholder,
                    onComposeStart = onComposeStart,
                    onLikeClick = onLikeClick,
                    onCollectClick = onCollectClick,
                    onCommentClick = onCommentCountClick,
                )
            }
        }
        }

        XhsOverlayInputBar(
            visible = state.overlay.visible,
            placeholder = state.overlay.placeholder,
            initialText = state.overlay.initialText,
            onSend = onOverlaySend,
            onDismiss = onOverlayDismiss,
            sendDisabledOverride = state.overlay.sending,
            dismissOnKeyboardHide = true,
        )
    }
}

@Composable
private fun NoteTopBar(
    note: Note?,
    followed: Boolean,
    isSelf: Boolean,
    onBack: () -> Unit,
    onAuthorClick: (Long) -> Unit,
    onFollowClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(XhsColor.Bg)) {
        Spacer(modifier = Modifier.statusBarsPadding())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.detailBar)
                .padding(start = Dimens.s4, end = Dimens.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XhsIconButton(
                iconRes = R.drawable.ic_chevron_left,
                onClick = onBack,
                contentDescription = "返回",
            )
            if (note == null) {

                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.width(Dimens.s4))

                XhsAvatar(
                    url = note.authorAvatar,
                    size = Dimens.avatarDetailAuthor,
                    modifier = Modifier
                        .requiredSize(Dimens.avatarDetailAuthor)
                        .clickable { onAuthorClick(note.authorId) },
                )
                Spacer(modifier = Modifier.width(Dimens.s16))
                Text(
                    text = note.authorLabel,
                    style = XhsType.topBarNickname,
                    color = XhsColor.Text1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,

                    modifier = Modifier
                        .weight(1f)
                        .clickable { onAuthorClick(note.authorId) },
                )

                if (!isSelf) {
                    XhsFollowPill(
                        followed = followed,
                        onToggle = onFollowClick,
                        followFg = XhsColor.Red,
                        followBg = Color.Transparent,
                        followedBg = Color.Transparent,
                        borderWidthPx = 2f,
                    )
                    Spacer(modifier = Modifier.width(Dimens.s8))
                }

                if (isSelf) com.xiaohongshu.app.core.ui.XhsTextAction("删除", onDelete, color = XhsColor.Danger)
            }
        }
        XhsDivider()
    }
}

@Composable
private fun NoteMedia(images: List<NoteImage>, ratio: Float) {
    if (images.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { images.size })
    val multiple = images.size > 1

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                XhsAsyncImage(
                    url = images[page].url,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
            if (multiple) {
                Text(
                    text = "${pagerState.currentPage + 1}/${images.size}",
                    style = XhsType.pageIndicator,
                    color = XhsColor.OnBadge,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(PageBadgeInset)
                        .clip(RoundedCornerShape(Dimens.radiusPill))
                        .background(XhsColor.ScrimGray)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        if (multiple) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.s8),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                images.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = Dimens.carouselDotGap / 2)
                            .size(Dimens.carouselDot)
                            .clip(RoundedCornerShape(Dimens.radiusPill))
                            .background(
                                if (index == pagerState.currentPage) XhsColor.Red else XhsColor.DotInactive,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteBody(note: Note, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth().padding(top = Dimens.s12, bottom = Dimens.s8)) {
        if (note.title.isNotBlank()) {
            Text(text = note.title, style = XhsType.detailTitle, color = XhsColor.Text1)
        }
        if (note.content.isNotBlank()) {
            Spacer(modifier = Modifier.height(Dimens.s8))
            Text(text = note.content, style = XhsType.body, color = XhsColor.Text1)
        }
        Spacer(modifier = Modifier.height(Dimens.s16))
        Text(
            text = Formatters.formatNoteTime(note.createdAt),
            style = XhsType.meta,
            color = XhsColor.Text2,
        )
        Spacer(modifier = Modifier.height(Dimens.s16))
    }
}

@Composable
private fun InlineCommentInputRow(
    myAvatar: String,
    placeholder: String,
    onComposeStart: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DetailContentPadding, vertical = Dimens.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        XhsAvatar(
            url = myAvatar,
            size = Dimens.avatarComment,
        )
        Spacer(modifier = Modifier.width(Dimens.s8))
        CommentInputPill(
            placeholder = placeholder,
            onClick = onComposeStart,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NoteBottomBar(
    note: Note,
    commentTotal: Int,
    placeholder: String,
    onComposeStart: () -> Unit,
    onLikeClick: () -> Unit,
    onCollectClick: () -> Unit,
    onCommentClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        XhsDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.detailBar)
                .padding(horizontal = Dimens.s16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CommentInputPill(
                placeholder = placeholder,
                onClick = onComposeStart,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(Dimens.s12))
            XhsInteractionAction(
                iconRes = R.drawable.ic_heart,
                activeIconRes = R.drawable.ic_heart_filled,
                active = note.liked,
                count = note.likeCount,
                zeroLabel = NoteTexts.Like,
                onClick = onLikeClick,
            )
            XhsInteractionAction(
                iconRes = R.drawable.ic_star,
                activeIconRes = R.drawable.ic_star_filled,
                active = note.collected,
                count = note.collectCount,
                zeroLabel = NoteTexts.Collect,
                onClick = onCollectClick,
                activeTint = XhsColor.Yellow,
            )
            XhsInteractionAction(
                iconRes = R.drawable.ic_comment,
                active = false,
                count = commentTotal,
                zeroLabel = NoteTexts.Comment,
                onClick = onCommentClick,
            )
        }
    }
}

@Composable
private fun NoteLoadingContent() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.RATIO_DETAIL_IMAGE)
                .background(XhsColor.PlaceholderBg),
            contentAlignment = Alignment.Center,
        ) {
            XhsSpinner(size = Dimens.s24)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DetailContentPadding, vertical = Dimens.s12),
        ) {
            XhsSkeletonBar(widthFraction = 0.62f)
            Spacer(modifier = Modifier.height(Dimens.s8))
            XhsSkeletonBar(widthFraction = 1f, height = Dimens.s8)
            Spacer(modifier = Modifier.height(Dimens.s8))
            XhsSkeletonBar(widthFraction = 0.88f, height = Dimens.s8)
        }
    }
}

@Composable
internal fun rememberInputPlaceholder(replyNickname: String?): String =
    remember(replyNickname) { NoteTexts.inputPlaceholder(replyNickname) }

internal object NoteTexts {
    const val LoadFailed = "笔记加载失败"
    const val ListFailed = "加载失败，请稍后重试"
    const val CommentsEmpty = "还没有评论哦"
    const val Like = "赞"
    const val Collect = "收藏"
    const val Comment = "评论"

    val EmptyInput = listOf(
        "说点什么...",
        "留下你精彩的评论吧",
        "友善发言，暖心互动",
        "来说说你的看法吧",
        "分享你的想法吧",
    )

    fun inputPlaceholder(replyNickname: String?): String =
        if (replyNickname.isNullOrBlank()) EmptyInput.random() else "回复 @$replyNickname："
}

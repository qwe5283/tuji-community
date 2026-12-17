package com.xiaohongshu.app.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.interact.InteractionStore
import com.xiaohongshu.app.core.list.PagedList
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.local.SessionManager
import com.xiaohongshu.app.data.repo.CommentRepository
import com.xiaohongshu.app.data.repo.FollowRepository
import com.xiaohongshu.app.data.repo.PostRepository
import com.xiaohongshu.app.domain.model.Comment
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.ReplyGroupState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal data class DetailLoadState(
    val loading: Boolean = true,
    val error: String? = null,
    val raw: Note? = null,
    val serverFollowed: Boolean = false,
)

internal data class DetailDisplay(
    val load: DetailLoadState,
    val note: Note?,
    val followed: Boolean,
    val isSelf: Boolean,
)

internal data class CommentsUiState(
    val items: List<Comment> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
    val endReached: Boolean = false,
) {

    val isEmpty: Boolean get() = loaded && error == null && items.isEmpty()

    val hasContent: Boolean get() = items.isNotEmpty()
}

internal data class NoteLocalState(

    val addedCount: Int = 0,
    val overlay: OverlayInputState = OverlayInputState(),
)

internal data class NoteDetailUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val note: Note? = null,
    val followed: Boolean = false,

    val isSelf: Boolean = false,

    val commentTotal: Int = 0,
    val comments: CommentsUiState = CommentsUiState(),
    val replyGroups: Map<Long, ReplyGroupState> = emptyMap(),

    val overlay: OverlayInputState = OverlayInputState(),
)

internal data class OverlayInputState(
    val visible: Boolean = false,
    val placeholder: String = "",

    val initialText: String = "",
    val replyParent: Comment? = null,
    val replyTarget: Comment? = null,
    val sending: Boolean = false,
)

internal class CommentsController(
    private val postId: Long,
    private val repository: CommentRepository,
    private val store: InteractionStore,
    private val toasts: ToastController,
    private val scope: CoroutineScope,
) {

    private val firstLevel = PagedList<Comment>(
        pageSize = CommentRepository.FIRST_LEVEL_PAGE_SIZE,
        keyOf = { it.id },
        toasts = toasts,
        fetch = { page, size -> repository.firstLevel(postId, page, size) },
    )

    val state: StateFlow<CommentsUiState> =
        combine(firstLevel.state, store.commentOverrides) { paged, _ ->
            CommentsUiState(
                items = paged.items.map { store.merge(it) },
                loading = paged.loading,
                loadingMore = paged.loadingMore,
                error = paged.error,
                loaded = paged.loaded,
                endReached = paged.endReached,
            )
        }.stateIn(scope, SharingStarted.Eagerly, CommentsUiState(loading = true))

    private val _groups = MutableStateFlow<Map<Long, ReplyGroupState>>(emptyMap())

    val groups: StateFlow<Map<Long, ReplyGroupState>> =
        combine(_groups, store.commentOverrides) { g, _ ->
            g.mapValues { it.value.copy(replies = store.mergeComments(it.value.replies)) }
        }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private val loadedBatches = mutableMapOf<Long, Int>()

    suspend fun refresh() {
        resetGroups()
        firstLevel.refresh()
    }

    suspend fun retry() {
        resetGroups()
        firstLevel.retry()
    }

    suspend fun loadMore() = firstLevel.loadMore()

    fun resetGroups() {
        loadedBatches.clear()
        _groups.value = emptyMap()
    }

    fun expandGroup(parent: Comment) {
        val current = _groups.value[parent.id] ?: ReplyGroupState(total = parent.replyCount)
        if (current.loading) return

        if (current.expanded && current.replies.size >= current.total) return

        val baseTotal = maxOf(current.total, parent.replyCount)
        putGroup(parent.id, current.copy(loading = true, total = baseTotal))

        scope.launch {
            val nextPage = (loadedBatches[parent.id] ?: 0) + 1
            when (val result = repository.replies(parent.id, nextPage, CommentRepository.BATCH_SIZE)) {
                is ApiResult.Ok -> {
                    loadedBatches[parent.id] = nextPage
                    val page = result.data
                    val merged = (current.replies + page.items).distinctBy { it.id }

                    val total = if (page.hasMore) {
                        maxOf(baseTotal, page.total.toInt(), merged.size + 1)
                    } else {
                        merged.size
                    }
                    putGroup(
                        parent.id,
                        ReplyGroupState(
                            replies = merged,
                            loading = false,
                            expanded = true,
                            total = total,
                        ),
                    )
                }
                else -> {
                    putGroup(parent.id, current.copy(loading = false))
                    toasts.show(result.userMessage())
                }
            }
        }
    }

    fun toggleCommentLike(commentId: Long) {
        val raw = rawComment(commentId) ?: return
        store.toggleCommentLike(raw)
    }

    suspend fun sendFirstLevel(content: String): Boolean =
        when (val result = repository.createFirstLevel(postId, content)) {
            is ApiResult.Ok -> {
                firstLevel.prepend(result.data)
                true
            }
            else -> {
                toasts.show(result.userMessage())
                false
            }
        }

    suspend fun sendReply(
        parent: Comment,
        replyUserId: Long,
        replyNickname: String,
        content: String,
    ): Boolean = when (val result = repository.createReply(postId, parent.id, replyUserId, content)) {
        is ApiResult.Ok -> {
            val created = if (result.data.replyUserNickname.isBlank()) {
                result.data.copy(replyUserNickname = replyNickname)
            } else {
                result.data
            }

            firstLevel.mutate { list ->
                list.map { if (it.id == parent.id) it.copy(replyCount = it.replyCount + 1) else it }
            }
            val before = _groups.value[parent.id] ?: ReplyGroupState(total = parent.replyCount)
            val replies = (before.replies + created).distinctBy { it.id }
            putGroup(
                parent.id,
                ReplyGroupState(
                    replies = replies,
                    loading = false,
                    expanded = true,
                    total = maxOf(before.total + 1, replies.size),
                ),
            )
            true
        }
        else -> {
            toasts.show(result.userMessage())
            false
        }
    }

    private fun putGroup(parentId: Long, value: ReplyGroupState) {
        _groups.value = _groups.value + (parentId to value)
    }

    private fun rawComment(id: Long): Comment? =
        firstLevel.state.value.items.firstOrNull { it.id == id }
            ?: _groups.value.values
                .asSequence()
                .flatMap { it.replies.asSequence() }
                .firstOrNull { it.id == id }
}

internal abstract class DetailViewModel(
    protected val postId: Long,
    private val postRepository: PostRepository,
    commentRepository: CommentRepository,
    private val followRepository: FollowRepository,
    protected val interactionStore: InteractionStore,
    private val sessionManager: SessionManager,
    protected val toasts: ToastController,
) : ViewModel() {

    protected val load = MutableStateFlow(DetailLoadState())

    val comments = CommentsController(postId, commentRepository, interactionStore, toasts, viewModelScope)

    protected val display: StateFlow<DetailDisplay> =
        combine(load, interactionStore.noteOverrides, interactionStore.followOverrides) { l, _, _ ->
            DetailDisplay(
                load = l,
                note = l.raw?.let { interactionStore.merge(it) },
                followed = l.raw?.let { interactionStore.followedOf(it.authorId, l.serverFollowed) } ?: false,
                isSelf = l.raw != null && l.raw.authorId == sessionManager.currentUserId,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, DetailDisplay(DetailLoadState(), null, false, false))

    protected fun loadDetail() {
        load.value = DetailLoadState(loading = true)
        viewModelScope.launch {
            when (val result = postRepository.detail(postId)) {
                is ApiResult.Ok -> {
                    load.value = DetailLoadState(
                        loading = false,
                        raw = result.data,
                        serverFollowed = result.data.followed,
                    )
                    syncFollowState(result.data)
                }
                else -> load.value = DetailLoadState(loading = false, error = result.userMessage())
            }
        }
    }

    protected fun retryDetail() = loadDetail()

    private suspend fun syncFollowState(note: Note) {
        if (!sessionManager.isLoggedIn) return
        if (note.authorId == sessionManager.currentUserId) return
        when (val result = followRepository.followed(note.authorId)) {
            is ApiResult.Ok -> if (load.value.raw?.id == note.id) {
                load.value = load.value.copy(serverFollowed = result.data)
            }
            else -> Unit
        }
    }

    private var deleting = false

    fun deleteOwnNote(onSuccess: () -> Unit) {
        if (deleting || !sessionManager.isLoggedIn || load.value.raw?.authorId != sessionManager.currentUserId) return
        deleting = true
        viewModelScope.launch {
            when (val result = postRepository.delete(postId)) {
                is ApiResult.Ok -> {
                    toasts.show("笔记已删除")
                    onSuccess()
                }
                else -> {
                    deleting = false
                    toasts.show(result.userMessage())
                }
            }
        }
    }

    fun toggleLike() {
        val raw = load.value.raw ?: return
        interactionStore.toggleLike(raw)
    }

    fun toggleCollect() {
        val raw = load.value.raw ?: return

        interactionStore.toggleCollect(raw)
    }

    fun toggleFollow() {
        val raw = load.value.raw ?: return
        if (raw.authorId == sessionManager.currentUserId) return
        interactionStore.toggleFollow(raw.authorId, load.value.serverFollowed)
    }

    fun toggleCommentLike(commentId: Long) = comments.toggleCommentLike(commentId)

    fun expandReplies(parent: Comment) = comments.expandGroup(parent)

    fun loadMoreComments() {
        viewModelScope.launch { comments.loadMore() }
    }
}

internal class NoteDetailViewModel(
    postId: Long,
    postRepository: PostRepository,
    commentRepository: CommentRepository,
    followRepository: FollowRepository,
    interactionStore: InteractionStore,
    sessionManager: SessionManager,
    toasts: ToastController,
) : DetailViewModel(
    postId, postRepository, commentRepository, followRepository, interactionStore, sessionManager, toasts,
) {

    private val local = MutableStateFlow(NoteLocalState())

    val state: StateFlow<NoteDetailUiState> =
        combine(display, comments.state, comments.groups, local) { d, cs, groups, l ->
            NoteDetailUiState(
                loading = d.load.loading,
                error = d.load.error,
                note = d.note,
                followed = d.followed,
                isSelf = d.isSelf,

                commentTotal = (d.load.raw?.commentCount ?: 0) + l.addedCount,
                comments = cs,
                replyGroups = groups,
                overlay = l.overlay,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, NoteDetailUiState())

    init {
        loadDetail()

        viewModelScope.launch { comments.refresh() }
    }

    fun retry() = retryDetail()

    fun retryComments() {
        viewModelScope.launch { comments.retry() }
    }

    fun openCommentInput() {
        local.value = local.value.copy(
            overlay = OverlayInputState(
                visible = true,
                placeholder = NoteTexts.inputPlaceholder(null),
            ),
        )
    }

    fun openReplyInput(parent: Comment, target: Comment) {
        local.value = local.value.copy(
            overlay = OverlayInputState(
                visible = true,
                placeholder = "回复 @${target.nickname}：",
                replyParent = parent,
                replyTarget = target,
            ),
        )
    }

    fun dismissOverlay() {
        local.value = local.value.copy(overlay = OverlayInputState())
    }

    fun sendOverlay(text: String) {
        val current = local.value
        val content = text.trim()
        val overlay = current.overlay
        if (content.isEmpty() || overlay.sending) return

        local.value = current.copy(overlay = overlay.copy(sending = true))
        viewModelScope.launch {
            val parent = overlay.replyParent
            val target = overlay.replyTarget
            val ok = if (parent != null && target != null) {
                val done = comments.sendReply(parent, target.userId, target.nickname, content)
                if (done) toasts.show("回复成功")
                done
            } else {
                comments.sendFirstLevel(content)
            }
            val latest = local.value
            local.value = latest.copy(
                addedCount = if (ok) latest.addedCount + 1 else latest.addedCount,

                overlay = if (ok) OverlayInputState() else overlay.copy(sending = false, initialText = content),
            )
        }
    }
}

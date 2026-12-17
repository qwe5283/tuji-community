package com.xiaohongshu.app.core.interact

import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.Code
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.api.CollectApi
import com.xiaohongshu.app.data.api.FollowApi
import com.xiaohongshu.app.data.api.LikeApi
import com.xiaohongshu.app.core.net.apiCall
import com.xiaohongshu.app.core.net.unwrap
import com.xiaohongshu.app.domain.model.Comment
import com.xiaohongshu.app.domain.model.Note
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 每页根据自己的原始状态计算计数差，避免新旧快照重复加减。 */
data class NoteInteraction(
    val liked: Boolean? = null,
    val collected: Boolean? = null,
)

/** 评论点赞的本地覆盖（同 [NoteInteraction] 的思路，只是没有收藏）。 */
data class CommentInteraction(
    val liked: Boolean? = null,
    val likeDelta: Int = 0,
    val likeBase: Boolean? = null,
)

/**
 * 全局互动状态中心（状态机的唯一实现）。
 *
 * 为什么需要它：同一个笔记会同时出现在首页卡片、搜索结果、个人主页、详情页；
 * 同一个作者会出现在详情作者栏与他人主页。若各页各自维护状态，从详情返回列表后
 * 赞数会「跳回去」。这里用一份 overrides 让所有页面读同一份真相。
 *
 * 笔记赞藏按字段串行提交目标值；关注、评论按序号忽略过期响应。
 * - 游客点击不进入本类——由调用方先做登录拦截。
 */
class InteractionStore(
    private val likeApi: LikeApi,
    private val collectApi: CollectApi,
    private val followApi: FollowApi,
    private val toasts: ToastController,
    /** 在途 toggle 的执行线程；测试注入 Unconfined 以内联驱动时序。 */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {

    /**
     * 在途 toggle 的执行域。**不得借用页面 ViewModel 的 scope**：退页销毁会取消协程，
     * 乐观覆盖量就成了孤儿——不回滚、无错误 Toast，且后续反向 toggle 会与服务端真实
     * 状态倒置。Main.immediate 让点击线程上乐观态同步生效（原 viewModelScope 同款行为）。
     */
    private var scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _noteOverrides = MutableStateFlow<Map<Long, NoteInteraction>>(emptyMap())
    val noteOverrides: StateFlow<Map<Long, NoteInteraction>> = _noteOverrides.asStateFlow()

    private val _followOverrides = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val followOverrides: StateFlow<Map<Long, Boolean>> = _followOverrides.asStateFlow()

    private val _commentOverrides = MutableStateFlow<Map<Long, CommentInteraction>>(emptyMap())
    val commentOverrides: StateFlow<Map<Long, CommentInteraction>> = _commentOverrides.asStateFlow()

    private enum class Action { Like, Collect }
    private class Pending(var target: Boolean)
    private val pending = mutableMapOf<Pair<Long, Action>, Pending>()
    private val followEpochs = mutableMapOf<Long, Long>()
    private val commentEpochs = mutableMapOf<Long, Long>()

    // ------------------------------------------------------------------ 读取合并

    fun merge(note: Note): Note {
        val ov = _noteOverrides.value[note.id] ?: return note
        val liked = ov.liked ?: note.liked
        val collected = ov.collected ?: note.collected
        return note.copy(
            liked = liked,
            collected = collected,
            likeCount = (note.likeCount + deltaFor(liked, note.liked)).coerceAtLeast(0),
            collectCount = (note.collectCount + deltaFor(collected, note.collected)).coerceAtLeast(0),
        )
    }

    fun mergeAll(notes: List<Note>): List<Note> = if (_noteOverrides.value.isEmpty()) notes else notes.map(::merge)

    /** 作者关注态合并（详情作者栏 / 他人主页）。 */
    fun followedOf(authorId: Long, serverValue: Boolean): Boolean =
        _followOverrides.value[authorId] ?: serverValue

    /** 评论点赞态合并（基准位判定同 [merge]）。 */
    fun merge(comment: Comment): Comment {
        val ov = _commentOverrides.value[comment.id] ?: return comment
        val liked = ov.liked ?: comment.liked
        return comment.copy(
            liked = liked,
            likeCount = (comment.likeCount + if (comment.liked == ov.likeBase) ov.likeDelta else 0).coerceAtLeast(0),
        )
    }

    fun mergeComments(comments: List<Comment>): List<Comment> =
        if (_commentOverrides.value.isEmpty()) comments else comments.map(::merge)

    // ------------------------------------------------------------------ 点赞笔记

    fun toggleLike(serverNote: Note) = toggle(serverNote, Action.Like)
    fun toggleCollect(serverNote: Note) = toggle(serverNote, Action.Collect)

    // 主线程每个键仅一个写入者。挂起期间点击只改变目标，失败回到最近确认值。
    private fun toggle(note: Note, action: Action) {
        scope.launch {
            val id = note.id
            val key = id to action
            val like = action == Action.Like
            var confirmed = if (like) merge(note).liked else merge(note).collected
            fun publish(value: Boolean) {
                val current = noteNow(id)
                putNote(id, if (like) current.copy(liked = value) else current.copy(collected = value))
            }
            pending[key]?.let {
                it.target = !it.target
                publish(it.target)
                return@launch
            }
            val request = Pending(!confirmed)
            pending[key] = request
            publish(request.target)
            while (pending[key] === request) {
                val target = request.target
                val write = apiCall {
                    if (like) likeApi.setPostLike(id, target).unwrap().liked
                    else collectApi.setCollect(id, target).unwrap().collected
                }
                if (pending[key] !== request) return@launch
                val result = when (write) {
                    is ApiResult.Ok, is ApiResult.Biz, ApiResult.Unauthorized -> write
                    else -> apiCall {
                        if (like) likeApi.postLikeStatus(id).unwrap().liked
                        else collectApi.collectStatus(id).unwrap().collected
                    }
                }
                if (pending[key] !== request) return@launch
                if (result is ApiResult.Ok) confirmed = result.data
                if (request.target != target) continue
                pending.remove(key)
                publish(confirmed)
                if (confirmed != target || result !is ApiResult.Ok) toasts.show(write.userMessage())
                invalidateCollections()
            }
        }
    }

    /**
     * 关注/取关。详情作者栏（描边胶囊）与他人主页（通栏大按钮）共用同一状态机。
     * 自己的笔记/主页不显示关注按钮，调用方负责不调用。在 [scope] 执行。
     */
    fun toggleFollow(authorId: Long, serverValue: Boolean) {
        scope.launch {
            val myEpoch = bumpEpoch(followEpochs, authorId)
            val before = _followOverrides.value[authorId]
            val intent = !(before ?: serverValue)
            putFollow(authorId, intent)

            val r = apiCall { followApi.toggleFollow(authorId).unwrap() }
            if (!isLatest(followEpochs, authorId, myEpoch)) return@launch // 陈旧响应整体丢弃

            when (r) {
                is ApiResult.Ok -> putFollow(authorId, r.data.followed)
                is ApiResult.Biz -> {
                    if (r.code in IDEMPOTENT_CODES || r.code == Code.CANNOT_FOLLOW_SELF) {
                        if (r.code == Code.CANNOT_FOLLOW_SELF) {
                            putFollow(authorId, before)
                            toasts.show("不能关注自己")
                        } else {
                            putFollow(authorId, intent)
                        }
                    } else {
                        putFollow(authorId, before)
                        toasts.show(r.userMessage())
                    }
                }
                else -> {
                    putFollow(authorId, before)
                    toasts.show(r.userMessage())
                }
            }
        }
    }

    // ------------------------------------------------------------------ 点赞评论

    /**
     * 评论点赞。
     * **[serverComment] 传服务端原值**，理由同 [toggleLike]。在 [scope] 执行。
     */
    fun toggleCommentLike(serverComment: Comment) {
        scope.launch {
            val myEpoch = bumpEpoch(commentEpochs, serverComment.id)
            val before = _commentOverrides.value[serverComment.id] ?: CommentInteraction()
            val intent = !(before.liked ?: serverComment.liked)

            putComment(
                serverComment.id,
                commentNow(serverComment.id).copy(liked = intent, likeBase = serverComment.liked, likeDelta = deltaFor(intent, serverComment.liked)),
            )

            val r = apiCall { likeApi.toggleCommentLike(serverComment.id).unwrap() }
            if (!isLatest(commentEpochs, serverComment.id, myEpoch)) return@launch // 陈旧响应整体丢弃

            when (r) {
                is ApiResult.Ok -> {
                    val authoritative = r.data.liked
                    putComment(
                        serverComment.id,
                        commentNow(serverComment.id).copy(liked = authoritative, likeBase = serverComment.liked, likeDelta = deltaFor(authoritative, serverComment.liked)),
                    )
                }
                is ApiResult.Biz -> {
                    if (r.code in IDEMPOTENT_CODES) {
                        putComment(
                            serverComment.id,
                            commentNow(serverComment.id).copy(liked = intent, likeBase = serverComment.liked, likeDelta = deltaFor(intent, serverComment.liked)),
                        )
                    } else {
                        putComment(serverComment.id, before)
                        toasts.show(r.userMessage())
                    }
                }
                else -> {
                    putComment(serverComment.id, before)
                    toasts.show(r.userMessage())
                }
            }
        }
    }

    // ------------------------------------------------------------------ 生命周期

    /**
     * 退出登录 / 会话失效时清空。这些覆盖量属于上一个用户，必须丢弃。
     *
     * 同时取消上一会话的全部在途 toggle 并重建执行域：
     * 只清覆盖量不清任务的话，旧账号的迟到响应仍会写回新会话。epoch 表**故意不清**——
     * 序号跨会话单调递增，旧会话的响应永远无法通过 [isLatest] 校验；清空会让新旧序号
     * 重新相等，旧响应借尸还魂。
     */
    fun clear() {
        pending.clear()
        scope.cancel()
        scope = CoroutineScope(SupervisorJob() + dispatcher)
        _noteOverrides.value = emptyMap()
        _followOverrides.value = emptyMap()
        _commentOverrides.value = emptyMap()
    }

    /** 发布成功、删除笔记、或从收藏列表取消收藏后，丢弃单条笔记的覆盖。 */
    fun forget(postId: Long) {
        pending.keys.removeAll { it.first == postId }
        _noteOverrides.value = _noteOverrides.value - postId
        // epoch 同样保留：删除条目会让下一次 toggle 从 1 重新计数，
        // 与该 id 在途请求的序号重新相等（理由同 [clear]）。
    }

    /**
     * 收藏/点赞列表的成员变化会使「我的收藏/赞过」列表失效；
     * 递增该版本号，订阅方可据此触发刷新（避免轮询或全局重建）。
     */
    private val _collectionVersion = MutableStateFlow(0)
    val collectionVersion: StateFlow<Int> = _collectionVersion.asStateFlow()

    /** 在收藏成功/取消后调用，通知依赖收藏集合的页面刷新。 */
    fun invalidateCollections() {
        _collectionVersion.value += 1
    }

    // ------------------------------------------------------------------ 内部

    private fun noteNow(id: Long): NoteInteraction = _noteOverrides.value[id] ?: NoteInteraction()

    private fun commentNow(id: Long): CommentInteraction = _commentOverrides.value[id] ?: CommentInteraction()

    /** 发出一次 toggle：序号 +1 并返回本次序号（Main 单线程访问，无需加锁）。 */
    private fun bumpEpoch(epochMap: MutableMap<Long, Long>, id: Long): Long {
        val next = (epochMap[id] ?: 0L) + 1L
        epochMap[id] = next
        return next
    }

    /** 响应仍属于该字段最新一次 toggle（期间无更新的 toggle 发出）。 */
    private fun isLatest(epochMap: MutableMap<Long, Long>, id: Long, epoch: Long): Boolean = epochMap[id] == epoch

    private fun putNote(id: Long, value: NoteInteraction) {
        _noteOverrides.value = _noteOverrides.value + (id to value)
    }

    private fun putFollow(id: Long, value: Boolean?) {
        _followOverrides.value = if (value == null) {
            // null = 回到「无覆盖」，用服务端值（回滚场景）
            _followOverrides.value - id
        } else {
            _followOverrides.value + (id to value)
        }
    }

    private fun putComment(id: Long, value: CommentInteraction) {
        _commentOverrides.value = _commentOverrides.value + (id to value)
    }

    /**
     * 相对 [serverBase] 快照计数的**净增量**：目标态与基准态相同 → 0；否则按翻转方向 ±1。
     * 每次 toggle 都以传入快照重新定基、重算（不累加）——各页缓存的快照基准不同，
     * 累加会让计数偏移（如卡片收藏 +1 后进详情取消，计数不回落）。
     */
    private fun deltaFor(target: Boolean, serverBase: Boolean): Int =
        if (target == serverBase) 0 else if (serverBase) -1 else 1

    private companion object {
        /** 已关注/未关注/已操作过/未操作过 —— 重复操作的业务冲突，不视为错误。 */
        val IDEMPOTENT_CODES = setOf(6001, 6002, 7001, 7002)
    }
}

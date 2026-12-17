package com.xiaohongshu.app.core.interact

import com.xiaohongshu.app.core.net.ApiEnvelope
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.api.CollectApi
import com.xiaohongshu.app.data.api.FollowApi
import com.xiaohongshu.app.data.api.LikeApi
import com.xiaohongshu.app.data.dto.CollectStatusDto
import com.xiaohongshu.app.data.dto.CollectToggleDto
import com.xiaohongshu.app.data.dto.FollowCountDto
import com.xiaohongshu.app.data.dto.FollowStatusDto
import com.xiaohongshu.app.data.dto.FollowToggleDto
import com.xiaohongshu.app.data.dto.FollowUserDto
import com.xiaohongshu.app.data.dto.LikeStatusDto
import com.xiaohongshu.app.data.dto.LikeToggleDto
import com.xiaohongshu.app.data.dto.PageDto
import com.xiaohongshu.app.data.dto.PostDto
import com.xiaohongshu.app.domain.model.Note
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 会话切换时互动状态的归属回归。
 *
 * 注入 Unconfined dispatcher：launch 内联执行到第一个挂起点，
 * toggle 接口用 Deferred 门控制响应时序，模拟迟到响应。
 */
class InteractionStoreTest {

    /** 每次调用登记一个门并挂起，测试按需放行，模拟迟到响应。 */
    private class GatedLikeApi : LikeApi {
        var status: Boolean? = null
        val targets = mutableListOf<Boolean>()
        val postToggles = mutableListOf<CompletableDeferred<ApiEnvelope<LikeToggleDto>>>()
        override suspend fun setPostLike(postId: Long, liked: Boolean): ApiEnvelope<LikeToggleDto> =
            CompletableDeferred<ApiEnvelope<LikeToggleDto>>().also { targets += liked; postToggles += it }.await()

        override suspend fun toggleCommentLike(commentId: Long): ApiEnvelope<LikeToggleDto> = error("unused")
        override suspend fun postLikeStatus(postId: Long): ApiEnvelope<LikeStatusDto> = ApiEnvelope(code = 200, data = LikeStatusDto(status ?: throw java.io.IOException()))
        override suspend fun commentLikeStatus(commentId: Long): ApiEnvelope<LikeStatusDto> = error("unused")
        override suspend fun likedPosts(userId: Long, pageNum: Int, pageSize: Int): ApiEnvelope<PageDto<PostDto>> = error("unused")
    }

    private class FakeCollectApi : CollectApi {
        override suspend fun setCollect(postId: Long, collected: Boolean) = ApiEnvelope(code = 200, data = CollectToggleDto(collected = collected))
        override suspend fun collectStatus(postId: Long): ApiEnvelope<CollectStatusDto> = error("unused")
        override suspend fun collectedPosts(userId: Long, pageNum: Int, pageSize: Int): ApiEnvelope<PageDto<PostDto>> = error("unused")
    }

    private class UnusedFollowApi : FollowApi {
        override suspend fun toggleFollow(userId: Long): ApiEnvelope<FollowToggleDto> = error("unused")
        override suspend fun followStatus(userId: Long): ApiEnvelope<FollowStatusDto> = error("unused")
        override suspend fun following(userId: Long, pageNum: Int, pageSize: Int): ApiEnvelope<PageDto<FollowUserDto>> = error("unused")
        override suspend fun followers(userId: Long, pageNum: Int, pageSize: Int): ApiEnvelope<PageDto<FollowUserDto>> = error("unused")
        override suspend fun count(userId: Long): ApiEnvelope<FollowCountDto> = error("unused")
    }

    private val unconfined: CoroutineDispatcher = Dispatchers.Unconfined

    private fun newStore(likeApi: LikeApi): InteractionStore =
        InteractionStore(likeApi, FakeCollectApi(), UnusedFollowApi(), ToastController(), dispatcher = unconfined)

    private fun note(id: Long = 1L, liked: Boolean = false, likeCount: Int = 0) = Note(
        id = id,
        authorId = 2L,
        authorNickname = "作者",
        authorAvatar = "",
        title = "标题",
        content = "正文",
        coverUrl = "",
        images = emptyList(),
        viewCount = 0,
        likeCount = likeCount,
        commentCount = 0,
        collectCount = 0,
        liked = liked,
    )

    @Test
    fun `clear 后上一会话的迟到响应不得写入新会话覆盖量`() {
        val likeApi = GatedLikeApi()
        val store = newStore(likeApi)
        val target = note()

        store.toggleLike(target) // 账号 A 尚未收到结果
        store.clear()
        store.toggleLike(target) // 账号 B 操作同一篇笔记

        likeApi.postToggles[1].complete(ApiEnvelope(code = 200, data = LikeToggleDto(liked = true)))
        val afterNew = store.noteOverrides.value[target.id]?.liked
        assertTrue("新会话的权威响应应生效", afterNew == true)

        likeApi.postToggles[0].complete(ApiEnvelope(code = 200, data = LikeToggleDto(liked = false)))
        assertTrue(
            "上一会话的迟到响应必须整体丢弃，不得覆盖新会话状态",
            store.noteOverrides.value[target.id]?.liked == true,
        )
    }

    @Test
    fun `clear 清空上一会话的覆盖量`() {
        val likeApi = GatedLikeApi()
        val store = newStore(likeApi)

        store.toggleLike(note())
        assertTrue(store.noteOverrides.value.isNotEmpty())

        store.clear()
        assertTrue(store.noteOverrides.value.isEmpty())
    }

    @Test
    fun serializesAndRollsBackToConfirmedValueOnly() {
        val api = GatedLikeApi()
        val store = newStore(api)
        repeat(4) { store.toggleLike(note()) }
        store.toggleCollect(note())
        assertTrue(api.targets == listOf(true))
        assertTrue(!store.merge(note()).liked)
        api.postToggles[0].completeExceptionally(java.io.IOException())
        assertTrue(api.targets == listOf(true, false))
        api.postToggles[1].completeExceptionally(java.io.IOException())
        assertTrue(!store.merge(note()).liked && store.merge(note()).collected)
    }

    @Test
    fun timeoutReadsServerAndAdjustsEachSnapshotOnce() {
        val api = GatedLikeApi()
        val store = newStore(api)
        api.status = true
        store.toggleLike(note())
        api.postToggles.single().completeExceptionally(java.io.IOException())
        val fresh = note(liked = true, likeCount = 1)
        assertTrue(store.merge(note()) == fresh && store.merge(fresh) == fresh)
        store.toggleLike(fresh)
        api.postToggles.last().complete(ApiEnvelope(code = 200, data = LikeToggleDto(liked = false)))
        assertTrue(store.merge(fresh) == note() && store.merge(note()) == note())
    }

    @Test
    fun coalescesClicksAndSeparatesPosts() {
        val api = GatedLikeApi()
        val store = newStore(api)
        repeat(3) { store.toggleLike(note()) }
        store.toggleLike(note(id = 2))
        assertTrue(api.targets == listOf(true, true))
        api.postToggles[1].complete(ApiEnvelope(code = 200, data = LikeToggleDto(true)))
        api.postToggles[0].complete(ApiEnvelope(code = 200, data = LikeToggleDto(true)))
        assertTrue(api.targets.size == 2)
        assertTrue(store.merge(note()).liked && store.merge(note(id = 2)).liked)
    }

    @Test
    fun secondFailureRestoresFirstConfirmedWrite() {
        val api = GatedLikeApi()
        val store = newStore(api)
        repeat(2) { store.toggleLike(note()) }
        api.postToggles.first().complete(ApiEnvelope(code = 200, data = LikeToggleDto(true)))
        assertTrue(!store.merge(note()).liked)
        api.postToggles.last().completeExceptionally(java.io.IOException())
        assertTrue(store.merge(note()).liked)
    }
}

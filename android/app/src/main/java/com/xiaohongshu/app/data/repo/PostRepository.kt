package com.xiaohongshu.app.data.repo

import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.apiCall
import com.xiaohongshu.app.core.net.map
import com.xiaohongshu.app.core.net.unwrap
import com.xiaohongshu.app.data.api.CollectApi
import com.xiaohongshu.app.data.api.LikeApi
import com.xiaohongshu.app.data.api.PostApi
import com.xiaohongshu.app.data.dto.CreatePostRequest
import com.xiaohongshu.app.data.dto.SortType
import com.xiaohongshu.app.data.dto.UpdatePostRequest
import com.xiaohongshu.app.data.mapper.*
import com.xiaohongshu.app.domain.model.FollowingFeedPage
import com.xiaohongshu.app.domain.model.Note
import com.xiaohongshu.app.domain.model.Paged

class PostRepository(
    private val postApi: PostApi,
    private val likeApi: LikeApi,
    private val collectApi: CollectApi,
) {

    private val _changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changes: kotlinx.coroutines.flow.SharedFlow<Unit> = _changes

    suspend fun feed(
        page: Int,
        pageSize: Int,
        keyword: String? = null,
        sortType: String? = null,
    ): ApiResult<Paged<Note>> = apiCall {
        postApi.list(
            pageNum = page,
            pageSize = pageSize,
            keyword = keyword,
            sortType = sortType,
        ).unwrap()
    }.map { it.toNotePage() }

    suspend fun followingFeed(page: Int, pageSize: Int): ApiResult<FollowingFeedPage> = apiCall {
        postApi.followingFeed(pageNum = page, pageSize = pageSize).unwrap()
    }.map {
        FollowingFeedPage(
            notes = Paged(
                items = it.records.toNoteList(),
                page = it.current.toInt(),
                total = it.total,
                pages = it.pages,
            ),
            followingAuthors = it.followingAuthors
                .distinctBy { author -> author.id }
                .take(FOLLOWING_AUTHOR_LIMIT)
                .map { author -> author.toDomain() },
        )
    }

    suspend fun userPosts(userId: Long, page: Int, pageSize: Int): ApiResult<Paged<Note>> = apiCall {
        postApi.userPosts(userId = userId, pageNum = page, pageSize = pageSize).unwrap()
    }.map { it.toNotePage() }

    suspend fun myPosts(page: Int, pageSize: Int): ApiResult<Paged<Note>> = apiCall {
        postApi.myPosts(pageNum = page, pageSize = pageSize).unwrap()
    }.map { it.toNotePage() }

    suspend fun likedPosts(userId: Long, page: Int, pageSize: Int): ApiResult<Paged<Note>> = apiCall {
        likeApi.likedPosts(userId = userId, pageNum = page, pageSize = pageSize).unwrap()
    }.map { it.toNotePage() }

    suspend fun collectedPosts(userId: Long, page: Int, pageSize: Int): ApiResult<Paged<Note>> = apiCall {
        collectApi.collectedPosts(userId = userId, pageNum = page, pageSize = pageSize).unwrap()
    }.map { it.toNotePage() }

    suspend fun detail(postId: Long): ApiResult<Note> = apiCall {
        postApi.detail(postId).unwrap()
    }.map { it.toDomain() }

    suspend fun create(
        title: String,
        content: String,
        imageUrls: List<String>,
    ): ApiResult<Note> = apiCall {
        postApi.create(
            CreatePostRequest(
                title = title,
                content = content,
                imageUrls = imageUrls,
            ),
        ).unwrap()
    }.map { it.toDomain() }.also { if (it is ApiResult.Ok) _changes.tryEmit(Unit) }

    suspend fun update(
        postId: Long,
        title: String? = null,
        content: String? = null,
        imageUrls: List<String>? = null,
    ): ApiResult<Note> = apiCall {
        postApi.update(
            UpdatePostRequest(id = postId, title = title, content = content, imageUrls = imageUrls),
        ).unwrap()
    }.map { it.toDomain() }

    suspend fun delete(postId: Long): ApiResult<Unit> = apiCall {
        postApi.delete(postId).unwrap()
    }.also { if (it is ApiResult.Ok) _changes.tryEmit(Unit) }

    suspend fun hotKeywords(): ApiResult<List<String>> = apiCall { postApi.hotKeywords().unwrap() }

    companion object {

        private const val FOLLOWING_AUTHOR_LIMIT = 10

        const val DEFAULT_SORT = SortType.LATEST

    }
}

package com.xiaohongshu.app.data.api

import com.xiaohongshu.app.core.net.ApiEnvelope
import com.xiaohongshu.app.data.dto.CreatePostRequest
import com.xiaohongshu.app.data.dto.FollowingFeedPageDto
import com.xiaohongshu.app.data.dto.PageDto
import com.xiaohongshu.app.data.dto.PostDto
import com.xiaohongshu.app.data.dto.UpdatePostRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface PostApi {

    @POST("api/post/create")
    suspend fun create(@Body body: CreatePostRequest): ApiEnvelope<PostDto>

    @PUT("api/post/update")
    suspend fun update(@Body body: UpdatePostRequest): ApiEnvelope<PostDto>

    @DELETE("api/post/delete/{postId}")
    suspend fun delete(@Path("postId") postId: Long): ApiEnvelope<Unit>

    @GET("api/post/{postId}")
    suspend fun detail(@Path("postId") postId: Long): ApiEnvelope<PostDto>

    @GET("api/post/list")
    suspend fun list(
        @Query("pageNum") pageNum: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("keyword") keyword: String? = null,
        @Query("sortType") sortType: String? = null,
    ): ApiEnvelope<PageDto<PostDto>>

    @GET("api/post/user/{userId}")
    suspend fun userPosts(
        @Path("userId") userId: Long,
        @Query("pageNum") pageNum: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("sortType") sortType: String? = null,
    ): ApiEnvelope<PageDto<PostDto>>

    @GET("api/post/my")
    suspend fun myPosts(
        @Query("pageNum") pageNum: Int,
        @Query("pageSize") pageSize: Int = 20,
        @Query("sortType") sortType: String? = null,
    ): ApiEnvelope<PageDto<PostDto>>

    @GET("api/post/following-feed")
    suspend fun followingFeed(
        @Query("pageNum") pageNum: Int,
        @Query("pageSize") pageSize: Int = 20,
    ): ApiEnvelope<FollowingFeedPageDto>

    @GET("api/post/hot-keywords")
    suspend fun hotKeywords(): ApiEnvelope<List<String>>

}

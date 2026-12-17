package com.xiaohongshu.app.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class PostDto(
    val id: Long = 0,
    val userId: Long = 0,
    val authorNickname: String = "",
    val authorAvatar: String = "",
    val title: String = "",
    val content: String = "",

    val coverImage: String = "",
    val images: List<PostImageDto> = emptyList(),
    val viewCount: Int = 0,
    val likeCount: Int = 0,

    val commentCount: Int = 0,
    val collectCount: Int = 0,
    val liked: Boolean = false,
    val collected: Boolean = false,
    val followed: Boolean = false,
    val status: Int = 1,
    val createTime: String = "",
    val updateTime: String = "",
)

@Serializable
data class FollowingFeedPageDto(
    val records: List<PostDto> = emptyList(),
    val total: Long = 0,
    val current: Long = 1,
    val pages: Long = 0,
    val followingAuthors: List<UserBriefDto> = emptyList(),
)

@Serializable
data class PostImageDto(
    val id: Long = 0,
    val imageUrl: String = "",
    val sortOrder: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
)

@Serializable
data class CreatePostRequest(
    val title: String,
    val content: String = "",
    val imageUrls: List<String> = emptyList(),
)

@Serializable
data class UpdatePostRequest(
    val id: Long,
    val title: String? = null,
    val content: String? = null,
    val imageUrls: List<String>? = null,
)

object SortType {
    const val LATEST = "latest"
    const val HOT = "hot"
}

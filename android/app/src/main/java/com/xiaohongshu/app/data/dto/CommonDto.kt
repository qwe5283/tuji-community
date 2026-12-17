package com.xiaohongshu.app.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class PageDto<T>(
    val records: List<T> = emptyList(),
    val total: Long = 0,
    val size: Long = 20,
    val current: Long = 1,
    val pages: Long = 0,
)

@Serializable
data class LikeToggleDto(val liked: Boolean = false, val message: String = "")

@Serializable
data class CollectToggleDto(val collected: Boolean = false, val message: String = "")

@Serializable
data class FollowToggleDto(val followed: Boolean = false, val message: String = "")

@Serializable
data class LikeStatusDto(val liked: Boolean = false)

@Serializable
data class CollectStatusDto(val collected: Boolean = false)

@Serializable
data class FollowStatusDto(val followed: Boolean = false)

@Serializable
data class FollowCountDto(
    val followingCount: Long = 0,
    val followersCount: Long = 0,
)

@Serializable
data class FollowUserDto(
    val id: Long = 0,
    val nickname: String = "",
    val avatar: String = "",
    val bio: String = "",
    val followTime: String = "",
    val followed: Boolean = false,
)

@Serializable
data class UploadResultDto(val url: String = "")

typealias KeywordListDto = List<String>

package com.xiaohongshu.app.domain.model

import com.xiaohongshu.app.core.design.Dimens

data class User(
    val id: Long,
    val username: String,
    val nickname: String,
    val avatar: String,

    val gender: Int,
    val phone: String,
    val email: String,
    val bio: String,
    val backgroundImage: String,
    val birthday: String,
    val region: String,
    val occupation: String,
    val school: String,
    val redId: String,
    val followingCount: Long,
    val followersCount: Long,
    val likeAndCollectCount: Long,

    val collectedPostCount: Long,

    val likedPostCount: Long,
) {
    val displayName: String get() = nickname.ifBlank { username }
    val displayRedId: String get() = redId.ifBlank { id.toString() }
    val hasGender: Boolean get() = gender == 1 || gender == 2

    companion object {
        val Empty = User(
            id = 0, username = "", nickname = "", avatar = "", gender = 0,
            phone = "", email = "", bio = "", backgroundImage = "", birthday = "",
            region = "", occupation = "", school = "", redId = "",
            followingCount = 0, followersCount = 0, likeAndCollectCount = 0,
            collectedPostCount = 0, likedPostCount = 0,
        )
    }
}

data class NoteImage(
    val url: String,
    val width: Int,
    val height: Int,
) {

    val ratio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height.toFloat() else Dimens.RATIO_TALL
}

data class Note(
    val id: Long,
    val authorId: Long,
    val authorNickname: String,
    val authorAvatar: String,
    val title: String,
    val content: String,
    val coverUrl: String,
    val images: List<NoteImage>,
    val viewCount: Int,
    val likeCount: Int,

    val commentCount: Int,
    val collectCount: Int,
    val liked: Boolean = false,
    val collected: Boolean = false,
    val followed: Boolean = false,
    val createdAt: Long = 0L,
) {

    val coverRatio: Float
        get() = (images.firstOrNull()?.ratio ?: Dimens.RATIO_TALL)
            .coerceIn(Dimens.RATIO_TALL, Dimens.RATIO_WIDE)

    val detailImages: List<NoteImage>
        get() = if (images.isNotEmpty()) images else listOf(NoteImage(coverUrl, 0, 0))

    val authorLabel: String get() = authorNickname.ifBlank { "图记用户" }
}

data class Comment(
    val id: Long,
    val postId: Long,
    val userId: Long,
    val nickname: String,
    val avatar: String,
    val content: String,

    val parentId: Long,
    val replyUserId: Long,
    val replyUserNickname: String,
    val likeCount: Int,
    val liked: Boolean,

    val replyCount: Int,
    val createdAt: Long,
) {
    val isReply: Boolean get() = parentId != 0L

    val displayContent: String
        get() = if (replyUserNickname.isNotBlank()) "回复 @$replyUserNickname：$content" else content
}

data class ReplyGroupState(

    val replies: List<Comment> = emptyList(),

    val loading: Boolean = false,

    val expanded: Boolean = false,

    val total: Int = 0,
) {

    val allLoaded: Boolean get() = expanded && replies.size >= total && !loading

    val canExpandMore: Boolean get() = !loading && replies.size < total

    companion object {
        val Idle = ReplyGroupState()
    }
}

data class NotificationItem(
    val id: Long,
    val senderId: Long,
    val senderNickname: String,
    val senderAvatar: String,
    val type: Int,
    val typeText: String,
    val postId: Long,
    val postCoverUrl: String,
    val commentId: Long,
    val content: String,
    val read: Boolean,
    val createdAt: Long,

    val replyContent: String = "",

    val rootCommentId: Long = 0,
) {

    val hasThumbnail: Boolean get() = postCoverUrl.isNotBlank()
}

data class UnreadCounts(
    val total: Long = 0,
    val likeCollect: Long = 0,
    val comment: Long = 0,
    val follow: Long = 0,
) {
    val hasAny: Boolean get() = total > 0

    companion object {
        val Empty = UnreadCounts()
    }
}

data class Paged<T>(
    val items: List<T>,
    val page: Int,
    val total: Long,
    val pages: Long,
) {
    val hasMore: Boolean get() = page < pages

    companion object {
        fun <T> empty() = Paged<T>(emptyList(), 0, 0, 0)
    }
}

data class FollowingFeedPage(
    val notes: Paged<Note>,
    val followingAuthors: List<UserBrief>,
)

data class Conversation(
    val id: Long,

    val peerId: Long,
    val peerNickname: String,
    val peerAvatar: String,
    val lastMessage: String,
    val lastTime: Long,

    val unread: Long,
) {
    val peerDisplayName: String get() = peerNickname.ifBlank { "图记用户" }
}

data class ImMessage(

    val id: Long,
    val conversationId: Long,

    val senderId: Long,
    val content: String,
    val time: Long,

    val clientId: String = "",
    val state: SendState = SendState.Sent,
) {
    enum class SendState {

        Sending,

        Sent,

        Failed,
    }

    val isMine: Boolean get() = senderId == LocalUserIdProvider.currentUserId

    companion object {

        var LocalIdSeed: Long = -1L
    }
}

object LocalUserIdProvider {
    @Volatile
    var currentUserId: Long = 0L
}

data class UserBrief(
    val id: Long,
    val nickname: String,
    val avatar: String,
    val bio: String,

    val redId: String = "",

    val followersCount: Long = 0,

    val followed: Boolean = false,
) {
    val displayRedId: String get() = redId.ifBlank { id.toString() }
}

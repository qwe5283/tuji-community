package com.xiaohongshu.app.navigation

object Routes {

    const val MAIN = "main"

    const val AUTH = "auth"

    const val SEARCH = "search"

    const val SEARCH_RESULT = "search/result"

    const val NOTE_DETAIL = "note"

    const val PUBLISH_FORM = "publish/form"

    const val USER_PROFILE = "user"

    const val EDIT_PROFILE = "profile/edit"

    const val NOTIFICATIONS = "notifications"

    const val CHAT = "chat"

    const val ARG_POST_ID = "postId"
    const val ARG_USER_ID = "userId"
    const val ARG_KEYWORD = "keyword"
    const val ARG_CATEGORY = "category"
    const val ARG_CONVERSATION_ID = "conversationId"
    const val ARG_PEER_ID = "peerId"
    const val ARG_PEER_NICKNAME = "peerNickname"
    const val ARG_PEER_AVATAR = "peerAvatar"

    // Navigation 按 URI 解码查询参数，表单编码中的 + 会被保留为字面量。
    private fun encodeArgument(value: String) =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun searchResult(keyword: String): String =
        "$SEARCH_RESULT?$ARG_KEYWORD=${encodeArgument(keyword)}"

    fun noteDetail(postId: Long): String = "$NOTE_DETAIL/$postId"

    fun userProfile(userId: Long): String = "$USER_PROFILE/$userId"

    fun notifications(category: Int): String = "$NOTIFICATIONS/$category"

    fun chat(
        conversationId: Long,
        peerId: Long,
        peerNickname: String = "",
        peerAvatar: String = "",
    ): String {
        val nick = encodeArgument(peerNickname)
        val avatar = encodeArgument(peerAvatar)
        return "$CHAT/$conversationId/$peerId?$ARG_PEER_NICKNAME=$nick&$ARG_PEER_AVATAR=$avatar"
    }

    const val NOTE_DETAIL_PATTERN = "$NOTE_DETAIL/{$ARG_POST_ID}"
    const val USER_PROFILE_PATTERN = "$USER_PROFILE/{$ARG_USER_ID}"
    const val NOTIFICATIONS_PATTERN = "$NOTIFICATIONS/{$ARG_CATEGORY}"
    const val SEARCH_RESULT_PATTERN = "$SEARCH_RESULT?$ARG_KEYWORD={$ARG_KEYWORD}"
    const val CHAT_PATTERN =
        "$CHAT/{$ARG_CONVERSATION_ID}/{$ARG_PEER_ID}?$ARG_PEER_NICKNAME={$ARG_PEER_NICKNAME}&$ARG_PEER_AVATAR={$ARG_PEER_AVATAR}"
}

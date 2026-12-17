package com.xiaohongshu.app.navigation

import com.xiaohongshu.app.data.dto.NotificationCategory

interface AppNavigator {

    fun back()

    fun toMain()

    fun toLogin()

    fun popLogin()

    fun toSearch()

    fun toSearchResult(keyword: String)

    fun toNoteDetail(postId: Long)

    fun toUserProfile(userId: Long)

    fun toEditProfile()

    fun toNotifications(category: NotificationCategory)

    fun toChat(conversationId: Long, peerId: Long, peerNickname: String = "", peerAvatar: String = "")

    fun toPublishForm()

}

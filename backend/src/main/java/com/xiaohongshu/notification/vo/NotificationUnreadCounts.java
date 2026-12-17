package com.xiaohongshu.notification.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "消息通知未读数与分类计数")
public record NotificationUnreadCounts(long unreadCount, long likeUnread, long commentUnread, long followUnread) {
}

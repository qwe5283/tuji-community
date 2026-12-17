package com.xiaohongshu.chat.vo;

import io.swagger.v3.oas.annotations.media.Schema;

public record ConversationVO(
        Long id,
        Long peerId,
        String peerNickname,
        String peerAvatar,
        String lastMessageContent,
        @Schema(description = "最后一条消息的本地时间，无消息时为空字符串",
                example = "2026-10-14T09:30:00")
        String lastMessageTime,
        @Schema(description = "对方发来且当前用户未读的消息数")
        long unreadCount
) {}

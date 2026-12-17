package com.xiaohongshu.chat.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public record ChatMessageVO(
        Long id,
        Long conversationId,
        Long senderId,
        String clientId,
        String content,
        @Schema(description = "消息类型，1 为文本", example = "1")
        int type,
        LocalDateTime createTime
) {}

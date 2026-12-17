package com.xiaohongshu.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SendChatMessageDTO(
        @Schema(description = "文本正文，首尾去空白后 1–500 字",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 500)
        String content,
        @Schema(description = "重试时复用的客户端消息 ID",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 128)
        String clientId
) {}

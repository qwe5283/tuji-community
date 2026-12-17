package com.xiaohongshu.chat.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record CreateConversationDTO(
        @Schema(description = "对方用户 ID", requiredMode = Schema.RequiredMode.REQUIRED)
        Long peerId
) {}

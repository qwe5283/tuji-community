package com.xiaohongshu.chat.vo;

import io.swagger.v3.oas.annotations.media.Schema;

public record ChatReadResultVO(@Schema(description = "本次标记为已读的消息数") int updated) {}

package com.xiaohongshu.chat.event;

public record ChatPush(Long userId, String type, Object data) {}

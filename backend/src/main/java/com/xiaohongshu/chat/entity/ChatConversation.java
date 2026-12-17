package com.xiaohongshu.chat.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("chat_conversation")
public class ChatConversation {
    private Long id;
    private Long userAId;
    private Long userBId;
    private Long lastMessageId;

    public Long peerId(Long userId) {
        return userAId.equals(userId) ? userBId : userAId;
    }
}

package com.xiaohongshu.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaohongshu.chat.entity.ChatConversation;
import com.xiaohongshu.chat.vo.ConversationVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ChatConversationMapper extends BaseMapper<ChatConversation> {

    String CONVERSATION_VIEW = """
            SELECT c.id, IF(c.user_a_id = #{userId}, c.user_b_id, c.user_a_id) AS peerId,
                   COALESCE(peer.nickname, '') AS peerNickname,
                   COALESCE(peer.avatar, '') AS peerAvatar,
                   COALESCE(last_msg.content, '') AS lastMessageContent,
                   COALESCE(DATE_FORMAT(last_msg.create_time, '%Y-%m-%dT%H:%i:%s'), '') AS lastMessageTime,
                   (SELECT COUNT(*) FROM chat_message unread
                    WHERE unread.conversation_id = c.id AND unread.sender_id <> #{userId}
                      AND unread.is_read = FALSE) AS unreadCount
            FROM chat_conversation c
            LEFT JOIN sys_user peer
              ON peer.id = IF(c.user_a_id = #{userId}, c.user_b_id, c.user_a_id) AND peer.deleted = 0
            LEFT JOIN chat_message last_msg ON last_msg.id = c.last_message_id
            """;

    @Select(CONVERSATION_VIEW + """
            WHERE (c.user_a_id = #{userId} OR c.user_b_id = #{userId}) AND c.last_message_id IS NOT NULL
            ORDER BY last_msg.create_time DESC, c.last_message_id DESC
            """)
    IPage<ConversationVO> selectConversations(Page<ConversationVO> page, @Param("userId") Long userId);

    @Select(CONVERSATION_VIEW + """
            WHERE c.user_a_id = #{userAId} AND c.user_b_id = #{userBId}
            """)
    ConversationVO selectPair(@Param("userId") Long userId, @Param("userAId") Long userAId,
                              @Param("userBId") Long userBId);

    @Insert("""
            INSERT INTO chat_conversation (user_a_id, user_b_id)
            VALUES (#{userAId}, #{userBId})
            ON DUPLICATE KEY UPDATE id = id
            """)
    void createPairIfMissing(@Param("userAId") Long userAId, @Param("userBId") Long userBId);

    @Select("""
            SELECT id, user_a_id, user_b_id, last_message_id
            FROM chat_conversation
            WHERE id = #{id} AND (user_a_id = #{userId} OR user_b_id = #{userId})
            FOR UPDATE
            """)
    ChatConversation lockMemberConversation(@Param("id") Long id, @Param("userId") Long userId);
}

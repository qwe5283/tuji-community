package com.xiaohongshu.chat.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.xiaohongshu.chat.dto.SendChatMessageDTO;
import com.xiaohongshu.chat.entity.ChatConversation;
import com.xiaohongshu.chat.entity.ChatMessage;
import com.xiaohongshu.chat.event.ChatPush;
import com.xiaohongshu.chat.mapper.ChatConversationMapper;
import com.xiaohongshu.chat.mapper.ChatMessageMapper;
import com.xiaohongshu.chat.vo.ChatMessageVO;
import com.xiaohongshu.chat.vo.ChatReadResultVO;
import com.xiaohongshu.chat.vo.ConversationVO;
import com.xiaohongshu.common.exception.BusinessException;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.file.service.FileService;
import com.xiaohongshu.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatService {
    private static final int TEXT_MESSAGE_TYPE = 1;
    private static final int MAX_CONTENT_LENGTH = 500;
    private static final int MAX_CLIENT_ID_LENGTH = 128;

    private final ChatConversationMapper conversationMapper;
    private final ChatMessageMapper messageMapper;
    private final UserMapper userMapper;
    private final FileService fileService;
    private final ApplicationEventPublisher events;

    public IPage<ConversationVO> conversations(Long userId, PageRequest page) {
        return conversationMapper.selectConversations(
                new Page<>(page.getPageNumSafe(), page.getPageSizeSafe()), userId)
                .convert(this::withPublicAvatar);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConversationVO getOrCreateConversation(Long userId, Long peerId) {
        if (peerId == null) {
            throw new BusinessException(ResultCode.PARAM_MISS);
        }
        if (peerId.equals(userId)) {
            throw new BusinessException(ResultCode.CHAT_SELF);
        }
        if (userMapper.selectById(peerId) == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        long userA = Math.min(userId, peerId);
        long userB = Math.max(userId, peerId);
        conversationMapper.createPairIfMissing(userA, userB);
        return withPublicAvatar(conversationMapper.selectPair(userId, userA, userB));
    }

    public IPage<ChatMessageVO> messages(Long userId, Long conversationId, PageRequest page) {
        ChatConversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null
                || (!conversation.getUserAId().equals(userId) && !conversation.getUserBId().equals(userId))) {
            throw new BusinessException(ResultCode.CHAT_NOT_FOUND);
        }

        // Android opens page 1 and prepends subsequent pages. Each page is in display order.
        Page<ChatMessage> messages = messageMapper.selectPage(
                new Page<>(page.getPageNumSafe(), page.getPageSizeSafe()),
                Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversationId)
                        .orderByDesc(ChatMessage::getId));
        Collections.reverse(messages.getRecords());
        return messages.convert(ChatService::toMessage);
    }

    @Transactional
    public ChatMessageVO send(Long userId, Long conversationId, SendChatMessageDTO request) {
        ChatConversation conversation = lockConversation(conversationId, userId);
        String content = request == null || request.content() == null ? "" : request.content().strip();
        if (content.isEmpty()) {
            throw new BusinessException(ResultCode.CHAT_INVALID_MESSAGE, "消息内容不能为空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ResultCode.CHAT_INVALID_MESSAGE, "消息不能超过 500 个字符");
        }
        String clientId = request.clientId() == null ? "" : request.clientId().strip();
        if (clientId.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_MISS);
        }
        if (clientId.length() > MAX_CLIENT_ID_LENGTH) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "clientId 过长");
        }

        ChatMessage existing = messageMapper.selectOne(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getSenderId, userId)
                .eq(ChatMessage::getClientId, clientId));
        if (existing != null) {
            return toMessage(existing);
        }

        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setSenderId(userId);
        message.setContent(content);
        message.setClientId(clientId);
        message.setIsRead(false);
        message.setCreateTime(LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
        messageMapper.insert(message);

        conversation.setLastMessageId(message.getId());
        conversationMapper.updateById(conversation);
        ChatMessageVO result = toMessage(message);
        events.publishEvent(new ChatPush(conversation.peerId(userId), "chat.msg", result));
        return result;
    }

    @Transactional
    public ChatReadResultVO markRead(Long userId, Long conversationId) {
        ChatConversation conversation = lockConversation(conversationId, userId);
        Long peerId = conversation.peerId(userId);
        int updated = messageMapper.update(null, Wrappers.<ChatMessage>lambdaUpdate()
                .eq(ChatMessage::getConversationId, conversationId)
                .eq(ChatMessage::getSenderId, peerId)
                .eq(ChatMessage::getIsRead, false)
                .set(ChatMessage::getIsRead, true));
        if (updated > 0) {
            events.publishEvent(new ChatPush(peerId, "chat.read",
                    Map.of("conversationId", conversationId, "readerId", userId)));
        }
        return new ChatReadResultVO(updated);
    }

    private ChatConversation lockConversation(Long conversationId, Long userId) {
        // Serialize sends and read receipts so the last message and unread state move together.
        ChatConversation conversation = conversationMapper.lockMemberConversation(conversationId, userId);
        if (conversation == null) {
            throw new BusinessException(ResultCode.CHAT_NOT_FOUND);
        }
        return conversation;
    }

    private ConversationVO withPublicAvatar(ConversationVO conversation) {
        return new ConversationVO(conversation.id(), conversation.peerId(), conversation.peerNickname(),
                fileService.publicUrl(conversation.peerAvatar()), conversation.lastMessageContent(),
                conversation.lastMessageTime(), conversation.unreadCount());
    }

    private static ChatMessageVO toMessage(ChatMessage message) {
        return new ChatMessageVO(message.getId(), message.getConversationId(), message.getSenderId(),
                message.getClientId(), message.getContent(), TEXT_MESSAGE_TYPE, message.getCreateTime());
    }
}

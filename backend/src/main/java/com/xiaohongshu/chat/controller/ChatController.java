package com.xiaohongshu.chat.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.xiaohongshu.chat.dto.CreateConversationDTO;
import com.xiaohongshu.chat.dto.SendChatMessageDTO;
import com.xiaohongshu.chat.service.ChatService;
import com.xiaohongshu.chat.vo.ChatMessageVO;
import com.xiaohongshu.chat.vo.ChatReadResultVO;
import com.xiaohongshu.chat.vo.ConversationVO;
import com.xiaohongshu.common.result.PageRequest;
import com.xiaohongshu.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "IM 私信")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;

    @Operation(summary = "查询有消息的私信会话", description = "按最后一条消息的时间倒序")
    @GetMapping("/conversations")
    public Result<IPage<ConversationVO>> conversations(@AuthenticationPrincipal Long userId,
                                                       @Valid @ParameterObject PageRequest page) {
        return Result.success(chatService.conversations(userId, page));
    }

    @Operation(summary = "创建或复用单聊会话", description = "同一对用户共用同一个会话")
    @PostMapping("/conversations")
    public Result<ConversationVO> createConversation(@AuthenticationPrincipal Long userId,
                                                     @RequestBody(required = false) CreateConversationDTO body) {
        return Result.success(chatService.getOrCreateConversation(userId, body == null ? null : body.peerId()));
    }

    @Operation(summary = "查询私信历史消息", description = "第 1 页包含最新消息，同页按消息 ID 升序")
    @GetMapping("/{conversationId}/messages")
    public Result<IPage<ChatMessageVO>> messages(@AuthenticationPrincipal Long userId,
                                                 @PathVariable Long conversationId,
                                                 @Valid @ParameterObject PageRequest page) {
        return Result.success(chatService.messages(userId, conversationId, page));
    }

    @Operation(summary = "发送文本私信", description = "同一发送者在同一会话内复用 clientId 时返回原消息")
    @PostMapping("/{conversationId}/messages")
    public Result<ChatMessageVO> send(@AuthenticationPrincipal Long userId,
                                      @PathVariable Long conversationId,
                                      @RequestBody SendChatMessageDTO body) {
        return Result.success("发送成功", chatService.send(userId, conversationId, body));
    }

    @Operation(summary = "标记对方的消息为已读")
    @PutMapping("/{conversationId}/read")
    public Result<ChatReadResultVO> markRead(@AuthenticationPrincipal Long userId,
                                             @PathVariable Long conversationId) {
        return Result.success("已读", chatService.markRead(userId, conversationId));
    }
}

package com.xiaohongshu.realtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.xiaohongshu.admin.AdminService.UserDisabled;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xiaohongshu.chat.event.ChatPush;
import com.xiaohongshu.common.result.ResultCode;
import com.xiaohongshu.notification.event.NotificationUnreadChanged;
import com.xiaohongshu.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.SessionLimitExceededException;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
@RequiredArgsConstructor
public class ChatWebSocketHandler extends AbstractWebSocketHandler {
    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int SEND_BUFFER_BYTES = 64 * 1024;

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final Map<Long, Map<String, WebSocketSession>> sessionsByUser = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Long userId = userId(session);
        WebSocketSession serialized = new ConcurrentWebSocketSessionDecorator(
                session, SEND_TIME_LIMIT_MS, SEND_BUFFER_BYTES);

        // Register only after the required first frame has been sent.
        serialized.sendMessage(frame("hello", Map.of("userId", userId)));
        sessionsByUser.compute(userId, (id, sessions) -> {
            if (!serialized.isOpen()) {
                return sessions;
            }
            if (sessions == null) {
                sessions = new ConcurrentHashMap<>();
            }
            sessions.put(serialized.getId(), serialized);
            return sessions;
        });
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        JsonNode type;
        try {
            JsonNode frame = objectMapper.readTree(message.getPayload());
            type = frame == null ? null : frame.get("type");
        } catch (JsonProcessingException e) {
            sendError(session, "帧不是合法 JSON");
            return;
        }
        if (type == null || !type.isTextual()) {
            sendError(session, "帧缺少 type 字段");
            return;
        }
        if ("ping".equals(type.textValue())) {
            sendToSession(session, frame("pong", Map.of()));
            return;
        }
        sendError(session, "未知帧类型: " + type.textValue());
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws IOException {
        sendError(session, "仅支持 JSON 文本帧");
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable failure) {
        removeSession(session);
        closeSession(session);
    }

    @TransactionalEventListener
    public void disconnectDisabledUser(UserDisabled event) {
        Map<String, WebSocketSession> sessions = sessionsByUser.remove(event.id());
        if (sessions != null) sessions.values().forEach(ChatWebSocketHandler::closeSession);
    }

    @TransactionalEventListener
    public void pushChat(ChatPush push) {
        push(sessionsByUser.get(push.userId()), push.type(), push.data());
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void pushNotificationUnread(NotificationUnreadChanged change) {
        Map<String, WebSocketSession> sessions = sessionsByUser.get(change.userId());
        if (sessions != null) {
            // Keep older count snapshots from being sent after a newer one.
            synchronized (sessions) {
                push(sessions, "notify.unread", notificationService.getUnreadCounts(change.userId()));
            }
        }
    }

    private void push(Map<String, WebSocketSession> sessions, String type, Object data) {
        if (sessions == null) {
            return;
        }
        try {
            TextMessage message = frame(type, data);
            sessions.values().forEach(session -> sendSafely(session, message));
        } catch (JsonProcessingException e) {
            log.warn("Unable to encode WebSocket frame of type {}", type, e);
        }
    }

    private void sendError(WebSocketSession session, String message) throws IOException {
        sendToSession(session, frame("error", Map.of("code", ResultCode.PARAM_ERROR.getCode(), "message", message)));
    }

    private void sendToSession(WebSocketSession session, TextMessage message) {
        Map<String, WebSocketSession> sessions = sessionsByUser.get(userId(session));
        if (sessions != null) {
            WebSocketSession serialized = sessions.get(session.getId());
            if (serialized != null) {
                sendSafely(serialized, message);
            }
        }
    }

    private void sendSafely(WebSocketSession session, TextMessage message) {
        try {
            if (session.isOpen()) {
                session.sendMessage(message);
            }
        } catch (IOException | IllegalStateException | SessionLimitExceededException e) {
            removeSession(session);
            closeSession(session);
        }
    }

    private void removeSession(WebSocketSession session) {
        sessionsByUser.computeIfPresent(userId(session), (id, sessions) -> {
            sessions.remove(session.getId());
            return sessions.isEmpty() ? null : sessions;
        });
    }

    private static void closeSession(WebSocketSession session) {
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException e) {
            log.debug("Unable to close WebSocket session", e);
        }
    }

    private TextMessage frame(String type, Object data) throws JsonProcessingException {
        return new TextMessage(objectMapper.writeValueAsString(new Frame(type, System.currentTimeMillis(), data)));
    }

    private static Long userId(WebSocketSession session) {
        return (Long) session.getAttributes().get(ChatHandshakeInterceptor.USER_ID);
    }

    private record Frame(String type, long ts, Object data) {}
}

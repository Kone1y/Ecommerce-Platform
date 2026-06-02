package com.ecommerce.notification.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final WebSocketSessionManager sessionManager;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = extractUserId(session);
        if (userId == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        sessionManager.register(userId, session);
        session.sendMessage(new TextMessage("{\"type\":\"CONNECTED\",\"data\":{\"message\":\"连接成功\"}}"));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if ("ping".equalsIgnoreCase(message.getPayload().trim())) {
            session.sendMessage(new TextMessage("pong"));
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        sessionManager.remove(session, extractUserId(session));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        sessionManager.remove(session, extractUserId(session));
    }

    public void sendToUser(Long userId, String message) {
        sessionManager.sendToUser(userId, message);
    }

    private Long extractUserId(WebSocketSession session) {
        try {
            Map<String, String> params = UriComponentsBuilder
                    .fromUri(session.getUri()).build()
                    .getQueryParams().toSingleValueMap();
            String userIdStr = params.get("userId");
            if (userIdStr != null && !userIdStr.isEmpty()) {
                return Long.parseLong(userIdStr);
            }
        } catch (Exception e) {
            log.warn("解析WebSocket参数失败: sessionId={}", session.getId());
        }
        return null;
    }
}

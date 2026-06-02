package com.ecommerce.notification.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class WebSocketSessionManager {

    private final Map<Long, Map<String, WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    public void register(Long userId, WebSocketSession session) {
        userSessions.computeIfAbsent(userId, k -> new ConcurrentHashMap<>())
                .put(session.getId(), session);
        log.info("WebSocket会话注册: userId={}, sessionId={}", userId, session.getId());
    }

    public void remove(WebSocketSession session, Long userId) {
        if (userId != null) {
            Map<String, WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session.getId());
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
            }
        }
    }

    public void sendToUser(Long userId, String message) {
        Map<String, WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        sessions.forEach((sessionId, session) -> {
            if (session.isOpen()) {
                try {
                    session.sendMessage(new TextMessage(message));
                } catch (IOException e) {
                    log.warn("WebSocket发送消息失败: userId={}, sessionId={}", userId, sessionId);
                    closeSession(session, userId);
                }
            } else {
                closeSession(session, userId);
            }
        });
    }

    public int getOnlineCount() {
        return userSessions.size();
    }

    private void closeSession(WebSocketSession session, Long userId) {
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException e) {
            log.warn("关闭WebSocket会话失败: sessionId={}", session.getId());
        }
        remove(session, userId);
    }
}

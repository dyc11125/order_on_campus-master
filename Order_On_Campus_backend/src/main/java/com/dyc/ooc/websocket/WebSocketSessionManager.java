package com.dyc.ooc.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 会话管理器 — userId ↔ sessions 双向映射
 */
@Slf4j
@Component
public class WebSocketSessionManager {

    /** userId → 该用户的所有 WebSocket 连接 */
    private final Map<Long, Set<WebSocketSession>> userSessions = new ConcurrentHashMap<>();

    /** sessionId → userId 反向索引 */
    private final Map<String, Long> sessionUsers = new ConcurrentHashMap<>();

    /**
     * 注册连接
     */
    public void register(Long userId, WebSocketSession session) {
        sessionUsers.put(session.getId(), userId);
        userSessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
        log.info("WebSocket 连接注册: userId={}, sessionId={}", userId, session.getId());
    }

    /**
     * 移除连接
     */
    public void remove(WebSocketSession session) {
        Long userId = sessionUsers.remove(session.getId());
        if (userId != null) {
            Set<WebSocketSession> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
            }
        }
        log.debug("WebSocket 连接断开: sessionId={}", session.getId());
    }

    /**
     * 给指定用户推送消息
     */
    public void sendToUser(Long userId, String message) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            log.info("[WS] 用户 {} 无在线连接，跳过推送", userId);
            return;
        }
        TextMessage textMessage = new TextMessage(message);
        int count = 0;
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                try {
                    synchronized (session) {
                        session.sendMessage(textMessage);
                    }
                    count++;
                } catch (IOException e) {
                    log.error("[WS] 推送失败: userId={}, sessionId={}", userId, session.getId(), e);
                }
            }
        }
        log.info("[WS] 已推送至 userId={}, sessions={}/{}", userId, count, sessions.size());
    }

    /**
     * 用户是否在线
     */
    public boolean isOnline(Long userId) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    public int getOnlineCount() {
        return sessionUsers.size();
    }
}

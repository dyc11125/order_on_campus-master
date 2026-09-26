package com.dyc.ooc.websocket;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;

/**
 * 订单通知 WebSocket 处理器
 * <p>
 * 连接 ws://host:port/ws/order （Token 不拼在 URL 中）
 * 连接建立后客户端需发送第一条消息进行认证：
 * {"type": "auth", "token": "xxx"}
 * <p>
 * 认证成功后即可接收推送消息。未认证的连接在超时后自动关闭。
 */
@Slf4j
@Component
public class OrderWebSocketHandler extends TextWebSocketHandler {

    /** 未认证连接超时（毫秒） */
    private static final long AUTH_TIMEOUT = 15000;

    @Autowired
    private WebSocketSessionManager sessionManager;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        // 连接建立后暂不注册，等待认证消息
        // 设置超时：如果 AUTH_TIMEOUT 内未认证则关闭
        session.getAttributes().put("authDeadline", System.currentTimeMillis() + AUTH_TIMEOUT);
        log.info("[WS] 新连接待认证: sessionId={}", session.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessionManager.remove(session);
        log.info("[WS] 连接关闭: sessionId={}", session.getId());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String payload = message.getPayload();

        // 心跳检测
        if ("ping".equals(payload)) {
            try {
                session.sendMessage(new TextMessage("pong"));
            } catch (Exception e) {
                log.error("心跳响应失败", e);
            }
            return;
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> msg = objectMapper.readValue(payload, Map.class);

            // 处理认证消息
            if ("auth".equals(msg.get("type"))) {
                handleAuth(session, (String) msg.get("token"));
                return;
            }

            // 已认证后的消息处理
            if (session.getAttributes().get("userId") != null) {
                log.debug("[WS] 收到消息: sessionId={}, payload={}", session.getId(), payload);
            } else {
                log.warn("[WS] 未认证的消息，忽略: sessionId={}", session.getId());
            }
        } catch (Exception e) {
            log.warn("[WS] 消息处理失败: sessionId={}, payload={}", session.getId(), payload, e);
        }
    }

    /**
     * 处理认证消息：验证 token 并注册会话
     */
    private void handleAuth(WebSocketSession session, String token) {
        if (token == null || token.isEmpty()) {
            log.warn("[WS] 认证失败：token 为空, sessionId={}", session.getId());
            sendAndClose(session, "auth_fail");
            return;
        }

        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                log.warn("[WS] 认证失败：token 无效, sessionId={}", session.getId());
                sendAndClose(session, "auth_fail");
                return;
            }

            Long userId = Long.parseLong(loginId.toString());
            session.getAttributes().put("userId", userId);
            sessionManager.register(userId, session);

            // 通知客户端认证成功
            sendMessage(session, "auth_ok");
            log.info("[WS] 用户认证成功: userId={}, sessionId={}, 当前在线: {}",
                    userId, session.getId(), sessionManager.getOnlineCount());
        } catch (Exception e) {
            log.error("[WS] 认证异常: sessionId={}", session.getId(), e);
            sendAndClose(session, "auth_fail");
        }
    }

    private void sendMessage(WebSocketSession session, String text) {
        try {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(text));
            }
        } catch (Exception e) {
            log.error("[WS] 发送失败", e);
        }
    }

    private void sendAndClose(WebSocketSession session, String text) {
        sendMessage(session, text);
        try {
            session.close(CloseStatus.POLICY_VIOLATION);
        } catch (Exception ignored) {}
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("WebSocket 传输异常: sessionId={}", session.getId(), exception);
        sessionManager.remove(session);
    }
}

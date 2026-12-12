package com.bank.mail.web.realtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fan-out hub for the real-time UI channels (§19.2): /ws/inbox, /ws/approval,
 * /ws/incident, /ws/dashboard. Domain services call {@link #broadcast} to push
 * events; the per-channel handler registers/unregisters sessions.
 */
@Component
public class RealtimeBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(RealtimeBroadcaster.class);

    private final ObjectMapper objectMapper;
    private final Map<String, Set<WebSocketSession>> channels = new ConcurrentHashMap<>();

    public RealtimeBroadcaster(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void register(String channel, WebSocketSession session) {
        channels.computeIfAbsent(channel, c -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void unregister(String channel, WebSocketSession session) {
        Set<WebSocketSession> sessions = channels.get(channel);
        if (sessions != null) {
            sessions.remove(session);
        }
    }

    /** Push {@code {type, payload}} to every subscriber of the channel. */
    public void broadcast(String channel, String type, Object payload) {
        Set<WebSocketSession> sessions = channels.get(channel);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(Map.of("type", type, "payload", payload));
            TextMessage message = new TextMessage(json);
            for (WebSocketSession session : sessions) {
                if (session.isOpen()) {
                    synchronized (session) {
                        session.sendMessage(message);
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Failed to broadcast {} to {}: {}", type, channel, e.getMessage());
        }
    }
}

package com.bank.mail.web.realtime;

import org.springframework.lang.NonNull;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/** One instance per channel; keeps the broadcaster's session set in sync. */
public class ChannelWebSocketHandler extends TextWebSocketHandler {

    private final String channel;
    private final RealtimeBroadcaster broadcaster;

    public ChannelWebSocketHandler(String channel, RealtimeBroadcaster broadcaster) {
        this.channel = channel;
        this.broadcaster = broadcaster;
    }

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        broadcaster.register(channel, session);
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        broadcaster.unregister(channel, session);
    }
}

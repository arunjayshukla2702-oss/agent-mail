package com.bank.mail.web.realtime;

import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** Registers the four real-time channels from §19.2. */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final RealtimeBroadcaster broadcaster;

    public WebSocketConfig(RealtimeBroadcaster broadcaster) {
        this.broadcaster = broadcaster;
    }

    @Override
    public void registerWebSocketHandlers(@NonNull WebSocketHandlerRegistry registry) {
        for (String channel : new String[] {"inbox", "approval", "incident", "dashboard"}) {
            registry.addHandler(new ChannelWebSocketHandler(channel, broadcaster), "/ws/" + channel)
                    .setAllowedOriginPatterns("*");
        }
    }
}

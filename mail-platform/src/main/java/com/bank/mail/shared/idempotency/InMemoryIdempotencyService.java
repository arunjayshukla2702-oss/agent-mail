package com.bank.mail.shared.idempotency;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * In-process dedup used when Redis is disabled (dev). Backed by a Caffeine cache
 * (also the L1 cache from §17). Single-node only — Redis is required for HA.
 */
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryIdempotencyService implements IdempotencyService {

    private final Cache<String, Boolean> seen = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofHours(24))
            .maximumSize(100_000)
            .build();

    @Override
    public synchronized boolean firstSeen(String key, Duration ttl) {
        if (seen.getIfPresent(key) != null) {
            return false;
        }
        seen.put(key, Boolean.TRUE);
        return true;
    }

    @Override
    public void release(String key) {
        seen.invalidate(key);
    }
}

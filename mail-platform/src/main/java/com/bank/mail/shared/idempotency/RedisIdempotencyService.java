package com.bank.mail.shared.idempotency;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/** Redis-backed dedup using SET key value NX EX ttl (§15.1 #2). */
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisIdempotencyService implements IdempotencyService {

    private static final String PREFIX = "idem:";
    private final StringRedisTemplate redis;

    public RedisIdempotencyService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean firstSeen(String key, Duration ttl) {
        Boolean set = redis.opsForValue().setIfAbsent(PREFIX + key, "1", ttl);
        return Boolean.TRUE.equals(set);
    }

    @Override
    public void release(String key) {
        redis.delete(PREFIX + key);
    }
}

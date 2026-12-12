package com.bank.mail.shared.idempotency;

import java.time.Duration;

/**
 * Cross-stage dedup (§15.4). {@code firstSeen(key)} returns true exactly once
 * for a given key within the TTL — the SET NX semantics from §15.1 #2.
 */
public interface IdempotencyService {

    /** @return true if this key has not been seen before (and reserves it). */
    boolean firstSeen(String key, Duration ttl);

    /**
     * Release a reservation (§B fix). Called when the work that a {@code firstSeen}
     * guarded fails, so a transient error is retried on the next poll instead of the
     * mail being silently dropped as a "duplicate".
     */
    void release(String key);
}

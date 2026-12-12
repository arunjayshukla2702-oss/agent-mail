package com.bank.mail.shared.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Durable domain event (§17 — Kafka as append-only event log for self-learning
 * replay and audit reconstruction). Kept deliberately generic so any module can
 * emit without a bespoke schema.
 *
 * @param eventId   unique id (idempotency on the consumer side)
 * @param type      e.g. ticket.created, ticket.status_changed, approval.decided
 * @param aggregate aggregate type, e.g. "ticket"
 * @param aggregateId aggregate id (ticket id, etc.)
 * @param occurredAt event time
 * @param payload   event body
 */
public record DomainEvent(
        UUID eventId,
        String type,
        String aggregate,
        String aggregateId,
        Instant occurredAt,
        Map<String, Object> payload) {

    public static DomainEvent of(String type, String aggregate, String aggregateId, Map<String, Object> payload) {
        return new DomainEvent(UUID.randomUUID(), type, aggregate, aggregateId, Instant.now(), payload);
    }
}

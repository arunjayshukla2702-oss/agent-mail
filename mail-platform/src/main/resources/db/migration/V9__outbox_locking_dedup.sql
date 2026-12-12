-- =============================================================================
--  V9 — Transactional outbox for outbound mail, optimistic locking on ticket,
--       and a durable inbound dedup receipt.
--
--  Fixes (architect review §B):
--   - dual-write: sends no longer happen inside the ingest/approve DB transaction;
--     a row is committed here and a relay dispatches it out-of-band.
--   - undo/stuck-send durability: the pending send lives in the DB, so a restart
--     during the 5s window does not lose it.
--   - outbound idempotency (§15.4): unique outbound_key.
--   - concurrent double-approve: ticket.version (JPA @Version) optimistic lock.
--   - inbound silent-loss: durable receipt lets a transient-failure retry proceed.
-- =============================================================================

-- Optimistic lock so two agents cannot both drive a ticket through approval.
ALTER TABLE ticket ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- Durable inbound dedup (survives process restart; complements the Redis fast-path
-- which is now released on failure so a transient error is retried, not dropped).
CREATE TABLE IF NOT EXISTS inbound_receipt (
    idempotency_key VARCHAR(80) PRIMARY KEY,
    internet_message_id VARCHAR(512),
    ticket_id           UUID,
    processed_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Transactional outbox for every outbound customer email.
CREATE TABLE IF NOT EXISTS outbound_message (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id           UUID NOT NULL REFERENCES ticket(id),
    outbound_key        VARCHAR(64) UNIQUE NOT NULL,   -- idempotency (§15.4)
    recipient           VARCHAR(256) NOT NULL,
    subject             VARCHAR(512),
    body                TEXT NOT NULL,
    conversation_id     VARCHAR(256),
    kind                VARCHAR(24) NOT NULL,          -- AUTO_ACK|AUTO_SEND|APPROVED_REPLY|MANUAL_REPLY|CO_SIGN
    sender_type         VARCHAR(16) NOT NULL,          -- SYSTEM|AI|HUMAN
    decision_by         UUID,
    draft_message_id    UUID,                          -- for AUTO_SEND: flip this draft to sent
    resolve_on_send     BOOLEAN NOT NULL DEFAULT true, -- transition ticket -> RESOLVED after send (acks = false)
    status              VARCHAR(16) NOT NULL DEFAULT 'PENDING', -- PENDING|SENDING|SENT|CANCELLED|FAILED
    undo_token          VARCHAR(64),
    send_after          TIMESTAMPTZ NOT NULL,
    attempts            INT NOT NULL DEFAULT 0,
    last_error          TEXT,
    provider_message_id VARCHAR(128),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at             TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_outbox_due ON outbound_message(status, send_after);
CREATE INDEX IF NOT EXISTS idx_outbox_undo ON outbound_message(undo_token) WHERE undo_token IS NOT NULL;

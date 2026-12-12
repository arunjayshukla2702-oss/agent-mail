-- =============================================================================
--  V1 — Extensions, RBAC, and the canonical ticket / message tables (§8.2)
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS vector;     -- pgvector (knowledge_chunk in V3)

-- ----------------------------------------------------------------------------
--  RBAC users (§16.6 roles: Monitoring / Semi-Tech / Tech / Compliance / Admin / Auditor)
-- ----------------------------------------------------------------------------
CREATE TABLE user_account (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username    VARCHAR(128) UNIQUE NOT NULL,
    email       VARCHAR(256) UNIQUE NOT NULL,
    full_name   VARCHAR(128),
    role        VARCHAR(32)  NOT NULL,      -- MONITORING|SEMI_TECH|TECH|COMPLIANCE|ADMIN|AUDITOR
    level       VARCHAR(32),                -- MONITORING|SEMI_TECH|TECH (operational tier)
    active      BOOLEAN      NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ----------------------------------------------------------------------------
--  ticket — the canonical ticket record (§8.2)
-- ----------------------------------------------------------------------------
CREATE TABLE ticket (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_number        VARCHAR(32) UNIQUE NOT NULL,         -- e.g. CC-2026-04-1183
    conversation_id      VARCHAR(256),                         -- Outlook thread (conversationId)
    internet_message_id  VARCHAR(512),
    customer_id          UUID,
    customer_email       VARCHAR(256),
    customer_name_masked VARCHAR(64),                          -- R*** K***
    category_code        VARCHAR(64),
    sub_category_code    VARCHAR(64),
    priority             VARCHAR(16),
    language             VARCHAR(8),
    sentiment            VARCHAR(32),
    entities             JSONB,
    status               VARCHAR(32) NOT NULL,                 -- NEW|OPEN|IN_PROGRESS|ESCALATED|PENDING_SECOND_APPROVAL|PENDING_SEND|RESOLVED|CLOSED|REOPENED
    assigned_level       VARCHAR(32),                          -- MONITORING|SEMI_TECH|TECH
    assigned_user_id     UUID,
    operation_mode       VARCHAR(16),                          -- effective mode at create time (MANUAL|SEMI_AUTO|AUTO)
    confidence           NUMERIC(4,3),
    reopen_count         INT NOT NULL DEFAULT 0,
    opened_at            TIMESTAMPTZ NOT NULL,
    reopened_at          TIMESTAMPTZ,
    last_message_at      TIMESTAMPTZ,
    resolved_at          TIMESTAMPTZ,
    closed_at            TIMESTAMPTZ,
    sla_due_at           TIMESTAMPTZ,
    sla_breached         BOOLEAN NOT NULL DEFAULT false,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ticket_status       ON ticket(status);
CREATE INDEX idx_ticket_conversation ON ticket(conversation_id);
CREATE INDEX idx_ticket_customer     ON ticket(customer_email);
CREATE INDEX idx_ticket_sla          ON ticket(sla_due_at) WHERE status NOT IN ('CLOSED', 'RESOLVED');

-- ----------------------------------------------------------------------------
--  ticket_message — the email thread (§8.2)
-- ----------------------------------------------------------------------------
CREATE TABLE ticket_message (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id        UUID NOT NULL REFERENCES ticket(id),
    direction        VARCHAR(16) NOT NULL,                     -- INBOUND|OUTBOUND
    sender_type      VARCHAR(16) NOT NULL,                     -- CUSTOMER|AI|HUMAN|SYSTEM
    sender_id        UUID,
    body_redacted    TEXT NOT NULL,
    body_hash        VARCHAR(64),
    is_ai_draft      BOOLEAN NOT NULL DEFAULT false,           -- true until approved
    is_internal_note BOOLEAN NOT NULL DEFAULT false,
    attachments_meta JSONB,
    sent_at          TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_msg_ticket ON ticket_message(ticket_id, created_at);

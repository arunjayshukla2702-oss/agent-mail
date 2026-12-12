-- =============================================================================
--  V2 — LLM generation, approval workflow, feedback, incidents, audit (§8.2)
-- =============================================================================

-- ----------------------------------------------------------------------------
--  generation_record — every LLM call (§8.2)
-- ----------------------------------------------------------------------------
CREATE TABLE generation_record (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id                UUID REFERENCES ticket(id),
    message_id               UUID REFERENCES ticket_message(id),
    purpose                  VARCHAR(32),                  -- CLASSIFY|DRAFT|REFORMAT
    retrieval_chunks         JSONB,
    prompt_template_id       VARCHAR(64),
    prompt_template_version  VARCHAR(32),
    prompt_hash              VARCHAR(64),
    live_data_snapshot       JSONB,
    tool_calls               JSONB,                        -- which @Tool methods invoked
    llm_request_redacted     JSONB,
    llm_response             JSONB,
    confidence               NUMERIC(4,3),
    grounding_score          NUMERIC(4,3),
    pii_safe                 BOOLEAN,
    tone_match               BOOLEAN,
    token_input              INT,
    token_output             INT,
    cost_inr                 NUMERIC(10,4),
    llm_provider             VARCHAR(32),                  -- claude|haiku|stub|local
    llm_model                VARCHAR(64),
    generated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    generation_latency_ms    INT
);
CREATE INDEX idx_generation_ticket ON generation_record(ticket_id);

-- ----------------------------------------------------------------------------
--  approval_record — every human gate decision (§8.2, §11)
-- ----------------------------------------------------------------------------
CREATE TABLE approval_record (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id           UUID NOT NULL REFERENCES ticket(id),
    generation_id       UUID REFERENCES generation_record(id),
    action              VARCHAR(32) NOT NULL,              -- APPROVE_SEND|MANUAL_REPLY|ESCALATE|REJECT|CO_SIGN
    required_level      VARCHAR(32),
    decision_by         UUID NOT NULL,
    decision_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    edited_body         TEXT,                              -- if human edited the draft
    decision_reason     VARCHAR(128),                      -- for MANUAL/ESCALATE/REJECT
    manual_override     BOOLEAN NOT NULL DEFAULT false,    -- §11A.4 override in Auto mode
    second_approver_id  UUID,                              -- for 2-eye review
    second_approval_at  TIMESTAMPTZ
);
CREATE INDEX idx_approval_ticket ON approval_record(ticket_id);

-- ----------------------------------------------------------------------------
--  feedback_record — training-signal source (§8.2, §14)
-- ----------------------------------------------------------------------------
CREATE TABLE feedback_record (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id            UUID REFERENCES ticket(id),
    generation_id        UUID REFERENCES generation_record(id),
    approval_id          UUID REFERENCES approval_record(id),
    source               VARCHAR(32) NOT NULL,             -- agent_edit|customer_csat|customer_re_reply|incident|a_b_test
    signal_type          VARCHAR(64),
    signal_value         JSONB,                            -- {score, edited_body, diff_summary}
    captured_by          UUID,
    captured_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    used_in_training_at  TIMESTAMPTZ
);
CREATE INDEX idx_feedback_unused ON feedback_record(used_in_training_at) WHERE used_in_training_at IS NULL;

-- ----------------------------------------------------------------------------
--  incident_record (§8.2, §15)
-- ----------------------------------------------------------------------------
CREATE TABLE incident_record (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id    UUID REFERENCES ticket(id),
    type         VARCHAR(64) NOT NULL,                     -- hallucination|pii_leak|wrong_send|sla_breach|duplicate|system_error
    severity     VARCHAR(16) NOT NULL,                     -- low|medium|high|critical
    detected_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    detected_by  VARCHAR(32),                              -- auto_scan|agent_report|customer_complaint|monitoring
    description  TEXT,
    resolution   TEXT,
    resolved_at  TIMESTAMPTZ,
    resolved_by  UUID,
    root_cause   TEXT
);
CREATE INDEX idx_incident_unresolved ON incident_record(resolved_at) WHERE resolved_at IS NULL;

-- ----------------------------------------------------------------------------
--  audit_log — append-only WORM (§8.2, §16.2)
-- ----------------------------------------------------------------------------
CREATE TABLE audit_log (
    id            BIGSERIAL PRIMARY KEY,
    occurred_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    actor_id      UUID,
    actor_type    VARCHAR(32),                             -- user|agent|ai|system
    action        VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64),
    resource_id   VARCHAR(128),
    details       JSONB
);
CREATE INDEX idx_audit_resource ON audit_log(resource_type, resource_id);
CREATE INDEX idx_audit_time     ON audit_log(occurred_at);

-- Enforce append-only at the DB layer (no UPDATE/DELETE on audit_log).
CREATE OR REPLACE FUNCTION audit_log_worm() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only (WORM); % is not permitted', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_log_worm
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_worm();

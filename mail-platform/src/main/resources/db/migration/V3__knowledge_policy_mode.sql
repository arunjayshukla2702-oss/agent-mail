-- =============================================================================
--  V3 — Knowledge base (pgvector), taxonomy, policy matrix, prompt templates,
--       operation mode config/history, training examples (§7.5, §8.3, §11A, §12)
-- =============================================================================

-- ----------------------------------------------------------------------------
--  32-category taxonomy (§3)
-- ----------------------------------------------------------------------------
CREATE TABLE category (
    code             VARCHAR(64) PRIMARY KEY,
    display_name     VARCHAR(128) NOT NULL,
    default_priority VARCHAR(16) NOT NULL,                  -- CRITICAL|HIGH|MEDIUM|LOW
    sort_order       INT NOT NULL
);

CREATE TABLE sub_category (
    code          VARCHAR(64) PRIMARY KEY,
    category_code VARCHAR(64) NOT NULL REFERENCES category(code),
    display_name  VARCHAR(128) NOT NULL
);

-- ----------------------------------------------------------------------------
--  knowledge_chunk — RAG corpus with pgvector embeddings (§8.3)
-- ----------------------------------------------------------------------------
CREATE TABLE knowledge_chunk (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content        TEXT NOT NULL,
    embedding      vector(1024),
    category_code  VARCHAR(64),
    language       VARCHAR(8),
    source         VARCHAR(64),                             -- template|policy_doc|prior_ticket|faq
    source_ref     VARCHAR(256),
    effective_date DATE,
    metadata       JSONB,
    content_tsv    tsvector GENERATED ALWAYS AS (to_tsvector('simple', content)) STORED,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_knowledge_embedding ON knowledge_chunk
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
CREATE INDEX idx_knowledge_filter ON knowledge_chunk(category_code, language);
CREATE INDEX idx_knowledge_fts    ON knowledge_chunk USING gin(content_tsv);

-- ----------------------------------------------------------------------------
--  prompt_template — DB-versioned, compliance-approved (§7.5)
-- ----------------------------------------------------------------------------
CREATE TABLE prompt_template (
    id                 VARCHAR(64) PRIMARY KEY,
    category_code      VARCHAR(64) NOT NULL,
    sub_category_code  VARCHAR(64),
    version            VARCHAR(32) NOT NULL,
    system_prompt      TEXT NOT NULL,
    user_template      TEXT NOT NULL,
    tone_profile       VARCHAR(32),
    is_active          BOOLEAN NOT NULL DEFAULT false,
    created_by         UUID,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    approved_at        TIMESTAMPTZ,
    approved_by        UUID,
    UNIQUE (category_code, sub_category_code, version)
);

-- ----------------------------------------------------------------------------
--  approval_policy — DB-driven approval matrix (§12)
-- ----------------------------------------------------------------------------
CREATE TABLE approval_policy (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_code            VARCHAR(64) NOT NULL,
    sub_category_code        VARCHAR(64),                   -- null = category default
    auto_ack                 BOOLEAN NOT NULL DEFAULT true,
    default_mode             VARCHAR(16) NOT NULL DEFAULT 'MANUAL',   -- MANUAL|SEMI_AUTO|AUTO
    auto_confidence_threshold NUMERIC(4,3) NOT NULL DEFAULT 0.90,
    max_mode_allowed         VARCHAR(16) NOT NULL DEFAULT 'AUTO',     -- policy ceiling
    min_approver_level       VARCHAR(32),                   -- MONITORING|SEMI_TECH|TECH
    requires_two_eye         BOOLEAN NOT NULL DEFAULT false,
    reopen_window_days       INT NOT NULL DEFAULT 30,
    sla_hours                INT,
    updated_by               UUID,
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    approved_by_compliance   UUID,
    approved_at              TIMESTAMPTZ,
    UNIQUE (category_code, sub_category_code)
);

-- ----------------------------------------------------------------------------
--  operation_mode_config + history (§11A.5)
-- ----------------------------------------------------------------------------
CREATE TABLE operation_mode_config (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_code            VARCHAR(64) NOT NULL,
    sub_category_code        VARCHAR(64),                   -- null = category default
    mode                     VARCHAR(16) NOT NULL,          -- MANUAL|SEMI_AUTO|AUTO
    auto_confidence_threshold NUMERIC(4,3) NOT NULL DEFAULT 0.90,
    promoted_at              TIMESTAMPTZ,
    promoted_by              UUID,
    approved_by_compliance   UUID,
    shadow_until             TIMESTAMPTZ,                   -- 7-day shadow period
    metrics_snapshot         JSONB,
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (category_code, sub_category_code)
);

CREATE TABLE operation_mode_history (
    id            BIGSERIAL PRIMARY KEY,
    category_code VARCHAR(64),
    old_mode      VARCHAR(16),
    new_mode      VARCHAR(16),
    changed_by    UUID,
    changed_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    reason        TEXT,
    evidence_url  TEXT
);

-- ----------------------------------------------------------------------------
--  training_example — promoted, anonymized, compliance-approved (§14.2)
-- ----------------------------------------------------------------------------
CREATE TABLE training_example (
    id                       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_code            VARCHAR(64),
    sub_category_code        VARCHAR(64),
    language                 VARCHAR(8),
    input_redacted           TEXT NOT NULL,
    expected_output          TEXT NOT NULL,
    quality_score            INT,                           -- 1-5
    source_feedback_id       UUID REFERENCES feedback_record(id),
    approved_for_training_at TIMESTAMPTZ,
    approved_by              UUID,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_training_category ON training_example(category_code, sub_category_code);

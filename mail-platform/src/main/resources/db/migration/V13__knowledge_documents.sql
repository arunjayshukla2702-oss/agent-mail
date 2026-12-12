-- =============================================================================
--  V13 — Governed knowledge base (§7.3, enterprise RAG).
--
--  A knowledge_document is the unit of governance: it is chunked + embedded into
--  knowledge_chunk rows that inherit its lifecycle status. Retrieval uses ACTIVE
--  chunks only, so drafts and retired content never ground a customer reply.
--
--  Two ingestion paths share one governed core (KnowledgeIngestionService):
--   - source='pipeline' : authoritative bulk load from a source-of-truth repo (ETL);
--   - source='upload'/'manual' : governed curation by COMPLIANCE/ADMIN via the UI.
-- =============================================================================

CREATE TABLE IF NOT EXISTS knowledge_document (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title          VARCHAR(256) NOT NULL,
    category_code  VARCHAR(64),
    language       VARCHAR(8) DEFAULT 'en',
    source         VARCHAR(32) NOT NULL,                 -- upload | pipeline | manual
    source_ref     VARCHAR(256),
    version        INT NOT NULL DEFAULT 1,
    status         VARCHAR(16) NOT NULL DEFAULT 'DRAFT',  -- DRAFT | ACTIVE | RETIRED
    effective_date DATE,
    content        TEXT,
    chunk_count    INT NOT NULL DEFAULT 0,
    created_by     UUID,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    activated_by   UUID,
    activated_at   TIMESTAMPTZ,
    retired_at     TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_kdoc_status ON knowledge_document(status, category_code);

-- Chunks now belong to a document and carry a lifecycle status for ACTIVE-only retrieval.
ALTER TABLE knowledge_chunk ADD COLUMN IF NOT EXISTS document_id UUID;
ALTER TABLE knowledge_chunk ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_knowledge_status ON knowledge_chunk(status);

-- =============================================================================
--  V10 — Track which model produced each knowledge_chunk embedding (§7.3
--        robustness). A model switch (hashing → BGE-M3, or a BGE version bump)
--        flips the marker so the bootstrap re-embeds only the stale rows.
-- =============================================================================

ALTER TABLE knowledge_chunk ADD COLUMN IF NOT EXISTS embedding_model VARCHAR(64);

-- Existing rows were embedded by the offline hashing stub (pre-BGE); mark them so
-- they get re-embedded with the real model on next boot.
UPDATE knowledge_chunk SET embedding_model = 'hashing-stub-1024'
WHERE embedding_model IS NULL AND embedding IS NOT NULL;

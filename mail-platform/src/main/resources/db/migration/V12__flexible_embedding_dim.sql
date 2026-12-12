-- =============================================================================
--  V12 — Make the embedding column dimension-flexible so any embedding model can
--        be plugged in without a schema change (bge-m3 = 1024, bge-small = 384,
--        a future model = N). The bootstrap re-embeds the whole corpus when the
--        model changes, so all live rows always share one dimension.
--
--  The ivfflat index required a fixed dimension; for the on-box knowledge corpus
--  (tens–hundreds of chunks) an exact scan of the cosine distance is instant, so
--  the index is dropped. Re-add a dimension-pinned HNSW/ivfflat index at scale.
-- =============================================================================

DROP INDEX IF EXISTS idx_knowledge_embedding;
ALTER TABLE knowledge_chunk ALTER COLUMN embedding TYPE vector;

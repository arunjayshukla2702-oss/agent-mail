-- =============================================================================
--  V7 — Concurrency-safe ticket numbering.
--
--  Found by the 100-mail stress test: numbering tickets via count(*)+1 collides
--  under concurrent ingestion (poller + manual pump), violating the unique
--  ticket_number constraint and losing the mail's idempotency key. A DB sequence
--  is atomic under any concurrency.
-- =============================================================================

CREATE SEQUENCE IF NOT EXISTS ticket_number_seq START WITH 1000 INCREMENT BY 1;

-- Bump the sequence past any existing tickets (idempotent on fresh databases).
SELECT setval('ticket_number_seq', GREATEST(1000, (SELECT count(*) FROM ticket) + 1000));

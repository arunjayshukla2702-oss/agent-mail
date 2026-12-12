-- =============================================================================
--  V11 — Field-level encryption for customer email (§16.1).
--   - customer_email now stores AES-GCM ciphertext (enc:v1:...); the app decrypts
--     on read via EncryptedStringConverter.
--   - customer_email_idx is a deterministic HMAC "blind index" for thread matching
--     (equality search without decrypting).
--  Column widened to hold ciphertext. Existing plaintext rows keep working
--  (the converter returns non-'enc:' values as-is; the blind index is backfilled
--  lazily on the next inbound for that thread).
-- =============================================================================

ALTER TABLE ticket ALTER COLUMN customer_email TYPE VARCHAR(512);
ALTER TABLE ticket ADD COLUMN IF NOT EXISTS customer_email_idx VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_ticket_customer_idx ON ticket(customer_email_idx, conversation_id);

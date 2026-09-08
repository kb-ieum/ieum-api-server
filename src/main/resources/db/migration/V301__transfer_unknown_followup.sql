ALTER TABLE "transaction"
    ADD COLUMN provider_transaction_id TEXT,
    ADD COLUMN unknown_recheck_due_at TIMESTAMPTZ,
    ADD COLUMN unknown_rechecked_at TIMESTAMPTZ;

CREATE INDEX idx_transaction_unknown_recheck
    ON "transaction" (unknown_recheck_due_at)
    WHERE status = 'unknown' AND unknown_rechecked_at IS NULL;

-- 이슈 #57. 금융 영속 구조.
-- 값과 관계의 출처: docs/backend/03-database.md 2절.

CREATE TABLE account_consent (
    consent_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    consent_type TEXT NOT NULL CHECK (consent_type IN ('inquiry', 'transfer')),
    consented_at TIMESTAMPTZ NOT NULL,
    consent_expires_at TIMESTAMPTZ,
    status TEXT NOT NULL CHECK (status IN ('active', 'expired', 'revoked'))
);

CREATE TABLE account (
    account_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    last_synced_consent_id TEXT REFERENCES account_consent (consent_id),
    bank_name TEXT NOT NULL,
    account_number_masked TEXT NOT NULL,
    account_type TEXT NOT NULL,
    balance NUMERIC NOT NULL,
    is_representative BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

ALTER TABLE "user"
    ADD CONSTRAINT fk_user_representative_account
        FOREIGN KEY (representative_account_id) REFERENCES account (account_id);

CREATE TABLE "transaction" (
    transaction_id TEXT PRIMARY KEY,
    account_id TEXT NOT NULL REFERENCES account (account_id),
    task_instance_id TEXT REFERENCES task_instance (instance_id),
    idempotency_key TEXT UNIQUE,
    status TEXT NOT NULL CHECK (status IN ('pending', 'completed', 'failed', 'unknown')),
    transaction_type TEXT NOT NULL CHECK (transaction_type IN ('입금', '출금', '이체')),
    amount NUMERIC NOT NULL,
    counterparty_name TEXT,
    memo TEXT,
    transacted_at TIMESTAMPTZ NOT NULL,
    balance_after NUMERIC,
    CONSTRAINT ck_transaction_completed_balance
        CHECK (status = 'completed' OR balance_after IS NULL)
);

CREATE TABLE autotransfer_rule (
    rule_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    target_org TEXT NOT NULL,
    amount NUMERIC NOT NULL,
    cycle TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('active', 'cancelled')),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE favorite_recipient (
    favorite_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    alias TEXT NOT NULL,
    account_number TEXT NOT NULL,
    bank_name TEXT NOT NULL,
    holder_name TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, alias)
);

CREATE TABLE card (
    card_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    card_company TEXT NOT NULL,
    card_name TEXT NOT NULL,
    card_number_masked TEXT NOT NULL,
    payment_due_day INTEGER NOT NULL CHECK (payment_due_day BETWEEN 1 AND 31),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE card_transaction (
    card_tx_id TEXT PRIMARY KEY,
    card_id TEXT NOT NULL REFERENCES card (card_id),
    merchant_name TEXT NOT NULL,
    amount NUMERIC NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE insurance_policy (
    policy_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    insurer_name TEXT NOT NULL,
    product_name TEXT NOT NULL,
    premium_amount NUMERIC NOT NULL,
    payment_status TEXT NOT NULL CHECK (payment_status IN ('정상납입', '연체', '납입완료')),
    next_payment_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_account_user ON account (user_id);
CREATE INDEX idx_account_consent_user_type ON account_consent (user_id, consent_type, status);
CREATE INDEX idx_transaction_account_date ON "transaction" (account_id, transacted_at DESC);
CREATE INDEX idx_card_user ON card (user_id);
CREATE INDEX idx_card_transaction_card_date ON card_transaction (card_id, approved_at DESC);
CREATE INDEX idx_insurance_policy_user ON insurance_policy (user_id);

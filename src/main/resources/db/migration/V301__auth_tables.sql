-- Issue #19, lane C: auth persistence. USER is a PostgreSQL reserved word.
-- String lengths are unspecified: use TEXT rather than inventing a maximum.
-- TODO(spec): phone number / credential / token hash UNIQUE constraints are not agreed.
-- TODO(spec): last_used_at and last_sensitive_auth_at are provisionally nullable.
-- TODO(integration): ACCOUNT / ADDRESS do not exist yet. Add USER's external FKs
-- in a new migration when those tables are available; do not edit applied V301.
-- TODO(integration): connect conversation_session.user_id after existing data and
-- conversation fixtures have USER rows. Never silently remove orphaned rows.

CREATE TABLE "user" (
    user_id TEXT PRIMARY KEY,
    phone_number TEXT NOT NULL,
    signup_at TIMESTAMPTZ NOT NULL,
    representative_account_id TEXT,
    home_address_id TEXT
);

CREATE TABLE device (
    device_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    registered_at TIMESTAMPTZ NOT NULL,
    last_sensitive_auth_at TIMESTAMPTZ
);

CREATE TABLE auth_credential (
    credential_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    device_id TEXT NOT NULL REFERENCES device (device_id),
    credential_type TEXT NOT NULL CHECK (credential_type IN ('PIN', 'BIOMETRIC')),
    credential_key TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ
);

CREATE TABLE auth_session (
    session_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    device_id TEXT NOT NULL REFERENCES device (device_id),
    access_token_hash TEXT NOT NULL,
    refresh_token_hash TEXT NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

COMMENT ON COLUMN auth_credential.credential_key IS
    'PIN: BCrypt hash only. BIOMETRIC: X.509 DER public key, unpadded Base64URL. No private keys or biometric data.';
COMMENT ON COLUMN device.last_sensitive_auth_at IS
    'Per-device sensitive authentication time. Nullability pending specification.';
COMMENT ON COLUMN auth_session.expires_at IS
    'Expiration supplied by caller. Access vs refresh expiration semantics pending specification.';

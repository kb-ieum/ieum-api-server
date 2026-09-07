-- 이슈 #19, 레인 C 인증 영속 구조. USER는 PostgreSQL 예약어이므로 따옴표로 감싼다.
-- 문자열 길이가 명세에 없으므로 임의의 최대 길이를 정하지 않고 TEXT를 사용한다.
-- UNIQUE와 NULL 허용 조건은 후속 합의 내용을 담은 V302에서 적용한다.
-- ACCOUNT와 ADDRESS 테이블은 아직 없으므로 USER의 외부 FK는 해당 테이블 생성 후
-- 새 마이그레이션으로 추가한다.
-- conversation_session.user_id FK는 기존 데이터와 테스트 데이터에 USER 행을 준비한 뒤
-- 새 마이그레이션으로 연결한다. 고아 데이터를 임의로 삭제하지 않는다.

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
    'PIN은 BCrypt 해시만 저장한다. BIOMETRIC은 X.509 DER 공개키를 패딩 없는 Base64URL로 저장한다. 개인키와 생체정보는 저장하지 않는다.';
COMMENT ON COLUMN device.last_sensitive_auth_at IS
    '기기별 마지막 민감정보 재인증 시각. 최초 인증 전에는 NULL이다.';
COMMENT ON COLUMN auth_session.expires_at IS
    'Refresh Token 만료 시각. Access Token 만료 시각은 JWT에 포함한다.';

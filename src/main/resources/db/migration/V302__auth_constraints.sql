-- 이슈 #19 후속 합의에서 확정한 인증 제약조건.

ALTER TABLE "user"
    ADD CONSTRAINT uq_user_phone_number UNIQUE (phone_number);

-- 인증수단과 세션의 사용자가 해당 기기의 소유자인지 복합 FK로 검증하기 위한 UNIQUE다.
ALTER TABLE device
    ADD CONSTRAINT uq_device_id_user_id UNIQUE (device_id, user_id);

ALTER TABLE auth_credential
    ADD CONSTRAINT uq_auth_credential_device_type UNIQUE (device_id, credential_type),
    ADD CONSTRAINT fk_auth_credential_device_owner
        FOREIGN KEY (device_id, user_id) REFERENCES device (device_id, user_id);

ALTER TABLE auth_session
    ADD CONSTRAINT uq_auth_session_access_token_hash UNIQUE (access_token_hash),
    ADD CONSTRAINT uq_auth_session_refresh_token_hash UNIQUE (refresh_token_hash),
    ADD CONSTRAINT fk_auth_session_device_owner
        FOREIGN KEY (device_id, user_id) REFERENCES device (device_id, user_id);

COMMENT ON COLUMN auth_session.expires_at IS
    'Refresh Token 만료 시각. Access Token 만료 시각은 JWT에 포함한다.';

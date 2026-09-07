-- Issue #19 follow-up decisions. V301 has already been published; keep its checksum stable.

ALTER TABLE "user"
    ADD CONSTRAINT uq_user_phone_number UNIQUE (phone_number);

-- The pair is referenced below to ensure that a credential/session user owns its device.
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
    'Refresh token expiration. Access token expiration is carried in the JWT.';

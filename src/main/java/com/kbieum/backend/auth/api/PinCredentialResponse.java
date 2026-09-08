package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.credential.AuthCredential;
import java.time.Instant;

public record PinCredentialResponse(
        @JsonProperty("credential_id") String credentialId,
        @JsonProperty("credential_type") String credentialType,
        @JsonProperty("created_at") Instant createdAt
) {
    static PinCredentialResponse from(AuthCredential credential) {
        return new PinCredentialResponse(credential.getCredentialId(),
                credential.getCredentialType().name(), credential.getCreatedAt());
    }
}

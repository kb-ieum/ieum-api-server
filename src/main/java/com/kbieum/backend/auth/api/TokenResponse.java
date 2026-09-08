package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.session.AuthSessionService;

public record TokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("access_expires_in") long accessExpiresIn
) {
    static TokenResponse from(AuthSessionService.IssuedSession session) {
        return new TokenResponse(session.accessToken(), session.refreshToken(),
                session.accessExpiresIn().toSeconds());
    }
}

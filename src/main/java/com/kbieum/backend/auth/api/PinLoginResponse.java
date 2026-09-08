package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.session.AuthSessionService;

public record PinLoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("access_expires_in") long accessExpiresIn,
        @JsonProperty("account_linked") boolean accountLinked
) {
    static PinLoginResponse from(AuthSessionService.IssuedSession session, boolean accountLinked) {
        return new PinLoginResponse(session.accessToken(), session.refreshToken(),
                session.accessExpiresIn().toSeconds(), accountLinked);
    }
}

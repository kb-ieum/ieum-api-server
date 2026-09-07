package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.session.AuthSessionService;

public record SmsLoginResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("access_expires_in") long accessExpiresIn,
        @JsonProperty("next_step") String nextStep,
        @JsonProperty("account_linked") boolean accountLinked
) {
    static SmsLoginResponse from(AuthSessionService.IssuedSession session, boolean accountLinked) {
        return new SmsLoginResponse(session.accessToken(), session.refreshToken(),
                session.accessExpiresIn().toSeconds(), "PIN_SETUP", accountLinked);
    }
}

package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.session.AuthSessionService;

public record SignupResponse(
        @JsonProperty("user_id") String userId,
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("access_expires_in") long accessExpiresIn,
        @JsonProperty("next_step") String nextStep
) {
    static SignupResponse from(SignupService.SignupResult result) {
        AuthSessionService.IssuedSession session = result.session();
        return new SignupResponse(result.userId(), session.accessToken(), session.refreshToken(),
                session.accessExpiresIn().toSeconds(), "PIN_SETUP");
    }
}

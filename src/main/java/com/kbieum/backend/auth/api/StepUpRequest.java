package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record StepUpRequest(
        StepUpMethod method,
        String pin,
        @JsonProperty("challenge_id") String challengeId,
        String signature
) {
}

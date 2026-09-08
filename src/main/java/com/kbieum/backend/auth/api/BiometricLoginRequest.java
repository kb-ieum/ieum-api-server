package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BiometricLoginRequest(
        @JsonProperty("challenge_id") String challengeId,
        String signature
) {}

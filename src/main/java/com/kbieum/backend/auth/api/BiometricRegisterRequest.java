package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record BiometricRegisterRequest(
        @JsonProperty("public_key") String publicKey,
        String algorithm
) {}

package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;

public record BiometricChallengeResponse(
        String challenge,
        @JsonProperty("expires_in") long expiresIn
) {
    static BiometricChallengeResponse from(BiometricChallengeStore.IssuedChallenge issued) {
        return new BiometricChallengeResponse(issued.challenge(), issued.expiresIn().toSeconds());
    }
}

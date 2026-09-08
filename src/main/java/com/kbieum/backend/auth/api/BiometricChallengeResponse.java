package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;

public record BiometricChallengeResponse(
        @JsonProperty("challenge_id") String challengeId,
        String challenge,
        @JsonProperty("expires_in") long expiresIn
) {
    static BiometricChallengeResponse from(BiometricChallengeStore.IssuedChallenge issued) {
        return new BiometricChallengeResponse(
                issued.challengeId(), issued.challenge(), issued.expiresIn().toSeconds());
    }
}

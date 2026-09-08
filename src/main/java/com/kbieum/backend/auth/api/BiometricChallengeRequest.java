package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.fasterxml.jackson.annotation.JsonProperty;

public record BiometricChallengeRequest(
        BiometricChallengePurpose purpose,
        @JsonProperty("action_progress_id") String actionProgressId
) {
}

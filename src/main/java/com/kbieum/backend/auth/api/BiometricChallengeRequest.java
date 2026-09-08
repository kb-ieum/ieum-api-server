package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.BiometricChallengePurpose;

public record BiometricChallengeRequest(BiometricChallengePurpose purpose) {
}

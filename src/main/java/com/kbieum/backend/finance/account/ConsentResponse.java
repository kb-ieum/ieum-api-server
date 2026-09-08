package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record ConsentResponse(
        @JsonProperty("consent_type") ConsentType consentType,
        ConsentStatus status,
        @JsonProperty("expires_at") Instant expiresAt
) {
    public static ConsentResponse from(AccountConsent consent) {
        return new ConsentResponse(consent.getConsentType(), consent.getStatus(), consent.getConsentExpiresAt());
    }
}

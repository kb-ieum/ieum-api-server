package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record StepUpResponse(
        @JsonProperty("verified_at") Instant verifiedAt,
        @JsonProperty("valid_for_sec") long validForSec
) {
}

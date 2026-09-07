package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ReservationAcceptedResponse(
        @JsonProperty("request_id") String requestId,
        @JsonProperty("poll_after_ms") long pollAfterMs
) {
}

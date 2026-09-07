package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ReservationCreateRequest(
        @JsonProperty("step_progress_id") String stepProgressId,
        @JsonProperty("org_id") String orgId,
        @JsonProperty("slot_id") String slotId
) {
    public boolean valid() {
        return present(stepProgressId) && present(orgId) && present(slotId);
    }

    private static boolean present(String value) {
        return value != null && !value.isBlank();
    }
}

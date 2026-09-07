package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ReservationDraftPatchRequest(
        @JsonProperty("org_id") String orgId,
        @JsonProperty("slot_id") String slotId
) {
    public boolean hasExactlyOneSelection() {
        return (orgId != null && slotId == null) || (orgId == null && slotId != null);
    }
}

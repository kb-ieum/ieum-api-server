package com.kbieum.backend.conversation.turn;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.contract.envelope.FieldView;

import java.util.List;

/** {@code GET /actions/{action_progress_id}} 응답 — ieum-spec/shared/04-endpoints.md 3-B절. */
public record ActionView(
        @JsonProperty("action_progress_id") String actionProgressId,
        @JsonProperty("action_id") String actionId,
        String label,
        String status,
        List<FieldView> fields,
        @JsonProperty("submit_label") String submitLabel
) {
}

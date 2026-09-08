package com.kbieum.backend.conversation.turn;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.contract.envelope.FieldView;

import java.util.List;

/** {@code PATCH /actions/{action_progress_id}/fields} 응답 — ieum-spec/shared/04-endpoints.md 3-1절. */
public record FieldsPatchResponse(List<FieldView> fields, @JsonProperty("all_required_filled") boolean allRequiredFilled) {
}

package com.kbieum.backend.conversation.turn;

import com.fasterxml.jackson.annotation.JsonProperty;

/** {@code POST /actions/{action_progress_id}/complete}의 {@code 202} 응답. ieum-spec/shared/04-endpoints.md 3-B절. */
public record ActionAcceptedResponse(

        @JsonProperty("request_id") String requestId,

        @JsonProperty("poll_after_ms") long pollAfterMs
) {
}

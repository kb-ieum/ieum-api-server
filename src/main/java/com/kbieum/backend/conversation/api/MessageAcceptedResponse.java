package com.kbieum.backend.conversation.api;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code POST /conversations/messages}의 {@code 202} 응답. {@code ieum-spec/shared/03-api-contract.md} 5절.
 */
public record MessageAcceptedResponse(

        @JsonProperty("session_id") String sessionId,

        @JsonProperty("request_id") String requestId,

        /** {@code app.session.poll-after-ms} 그대로. 앱은 이 값을 폴링 주기로 쓴다(재빌드 없이 조정하려고). */
        @JsonProperty("poll_after_ms") long pollAfterMs
) {
}

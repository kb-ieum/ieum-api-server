package com.kbieum.backend.conversation.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.envelope.TurnContext;

import java.util.Locale;

/**
 * {@code GET /conversations/messages/{request_id}} 폴링 응답. {@code ieum-spec/shared/03-api-contract.md} 5절.
 *
 * <p>{@code ready} 상태일 때는 {@link Envelope}(4절)와 같은 필드를 {@code status}와 함께
 * 얹어 내려보낸다 — 대화 응답 형태를 두 곳에서 따로 정의하지 않는다.
 *
 * <p>⚠️ {@link NextDirective.Kind}·{@link com.kbieum.backend.contract.value.ActionProgressId}가
 * 아직 소문자/평문 직렬화 규칙을 갖고 있지 않아, {@code next}·{@code context}가 실제 값을
 * 담는 시점(이슈 #6 이후)에 별도 직렬화 설정이 필요할 수 있다. 이 이슈에서는 항상 null이라
 * 드러나지 않는다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TurnPollResponse(

        Status status,

        String message,

        @JsonProperty("audio_url") String audioUrl,

        NextDirective next,

        TurnContext context
) {

    public enum Status {
        PROCESSING, READY, FAILED;

        @JsonValue
        public String value() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static TurnPollResponse processing() {
        return new TurnPollResponse(Status.PROCESSING, null, null, null, null);
    }

    public static TurnPollResponse ready(Envelope envelope) {
        return new TurnPollResponse(Status.READY, envelope.message(), envelope.audioUrl(), envelope.next(), envelope.context());
    }

    public static TurnPollResponse failed(String message) {
        return new TurnPollResponse(Status.FAILED, message, null, null, null);
    }
}

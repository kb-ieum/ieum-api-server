package com.kbieum.backend.conversation.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

/**
 * {@code POST /conversations/messages} 요청 본문. {@code ieum-spec/shared/04-endpoints.md} 3절과 1:1.
 */
public record MessageRequest(

        /** 온디바이스 STT 결과 원문(정규화 전). 금융 도메인 정규화는 서버(nlu/postprocess) 몫이다. */
        @NotBlank String text,

        @JsonProperty("stt_meta") SttMeta sttMeta
) {

    public record SttMeta(

            /** OS 인식기 신뢰도. 없으면 null. */
            Double confidence,

            /** 이 발화 전까지의 인식 실패 횟수. 클라이언트만 아는 값 — CHN-02 재시도 신호로 쓰인다. */
            @JsonProperty("retry_count") Integer retryCount,

            /** {@code "voice" | "text"}. 3회 연속 인식 실패 후 터치 전환되면 {@code "text"}. */
            @JsonProperty("input_method") String inputMethod
    ) {
    }
}

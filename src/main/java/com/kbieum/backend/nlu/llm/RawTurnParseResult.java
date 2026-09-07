package com.kbieum.backend.nlu.llm;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * LLM 응답 JSON을 그대로 받는 와이어 형식 — {@link TurnParseResult}와 필드는 같지만
 * {@code slots}만 다르다.
 *
 * <p>★ OpenAI strict 구조화 출력은 키가 동적인 객체({@code additionalProperties}가 열린
 * 중첩 object)를 표현할 수 없다. {@code slots}(발화에서 채워진 필드, key가 업무마다 다름)는
 * 그래서 스키마상 <b>JSON 문자열</b>로 받고, {@link TurnParser}가 역직렬화해
 * {@code Map<String, Object>}로 바꾼다.
 */
record RawTurnParseResult(
        @JsonProperty("is_answer_to_question") Boolean isAnswerToQuestion,
        @JsonProperty("task_candidates") List<RawTaskCandidate> taskCandidates,
        @JsonProperty("residual_text") String residualText,
        @JsonProperty("safety_category") TurnParseResult.SafetyCategory safetyCategory,
        @JsonProperty("empathy_line") String empathyLine
) {

    record RawTaskCandidate(
            @JsonProperty("task_type_id") String taskTypeId,
            String slots,
            double confidence,
            @JsonProperty("mention_order") int mentionOrder
    ) {
    }
}

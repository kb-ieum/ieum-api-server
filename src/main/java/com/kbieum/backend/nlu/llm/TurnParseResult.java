package com.kbieum.backend.nlu.llm;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * LLM 턴 파싱의 최종 산출물 — docs/backend/04-conversation-pipeline.md 3-3절 출력 계약.
 *
 * <p>{@code slot_updates}는 문서에 "★ 미사용 (2026-09-07)"으로 명시돼 있어 이 record에 넣지
 * 않는다.
 *
 * @param isAnswerToQuestion 마지막 시스템 질문이 없으면 {@code null}
 * @param taskCandidates     0개 이상. {@link TaskCandidate#taskTypeId()}는 nullable
 * @param residualText       업무로 분류되지 않은 부분 — 잡담 응답의 소재
 * @param safetyCategory     3범주
 * @param empathyLine        업무 문장 앞에 붙일 한 마디. 부적절하면 {@code null}
 */
public record TurnParseResult(
        Boolean isAnswerToQuestion,
        List<TaskCandidate> taskCandidates,
        String residualText,
        SafetyCategory safetyCategory,
        String empathyLine
) {

    /**
     * @param taskTypeId  카탈로그 enum 중 하나, 또는 특정할 수 없으면 {@code null}
     * @param slots       발화에서 채워진 슬롯 (필드 key → 값)
     * @param confidence  LLM 자기보고 신뢰도 — ★ 폐기 기준이 아니라 확인 방식 분기(0.7)에만 쓴다
     * @param mentionOrder 발화 내 언급 순서
     */
    public record TaskCandidate(
            String taskTypeId,
            Map<String, Object> slots,
            double confidence,
            int mentionOrder
    ) {
    }

    /** 3-3절 안전 범주. */
    public enum SafetyCategory {
        @JsonProperty("normal") NORMAL,
        @JsonProperty("out_of_scope") OUT_OF_SCOPE,
        @JsonProperty("crisis") CRISIS
    }

    /**
     * 파싱 실패(타임아웃·재시도 소진·스키마 위반) 시 폴백 — 3-8절 "실패 시 잡담 분기로
     * 폴백"을 이 컴포넌트 경계 안에서 표현한 것. 호출자는 이 결과를 일반 잡담 턴처럼 다루면 된다.
     */
    static TurnParseResult chitchatFallback(String rawText) {
        return new TurnParseResult(null, List.of(), rawText, SafetyCategory.NORMAL, null);
    }
}

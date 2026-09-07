package com.kbieum.backend.nlu.llm;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * {@link TurnParser}에 넘기는 턴 컨텍스트(매 턴 변동) — 3-2절 우측 상자.
 *
 * @param recentTurns          최근 대화, 최대 3턴, 오래된 순
 * @param lastSystemQuestion   직전에 시스템이 사용자에게 물어본 질문. 없으면 {@code null}
 * @param inProgressTaskTypeId 진행중 업무의 {@code task_type_id}. 없으면 {@code null}
 * @param inProgressFields     진행중 업무에 지금까지 채워진 필드. 진행중 업무가 없으면 빈 맵
 * @param today                오늘 날짜(KST) — 날짜 표현 해석 기준
 * @param normalizedText       nlu/postprocess가 정규화한 새 발화
 * @param rawText               STT 원문
 */
public record TurnParseRequest(
        List<String> recentTurns,
        String lastSystemQuestion,
        String inProgressTaskTypeId,
        Map<String, Object> inProgressFields,
        LocalDate today,
        String normalizedText,
        String rawText
) {
}

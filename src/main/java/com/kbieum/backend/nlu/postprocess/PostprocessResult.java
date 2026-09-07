package com.kbieum.backend.nlu.postprocess;

import java.util.List;

/**
 * {@link SttPostprocessor}의 결과. {@code normalizedText}는 LLM 파싱 입력으로,
 * {@code rawText}는 화면 표시·감사 로그용으로 함께 내려간다
 * (docs/backend/04-conversation-pipeline.md 2-7절).
 *
 * @param normalizedText 정규화된 텍스트 (LLM 입력)
 * @param rawText        STT 원문
 * @param normalizations 치환 이력 (로그 전용, DB 미저장)
 */
public record PostprocessResult(String normalizedText, String rawText, List<Normalization> normalizations) {
}

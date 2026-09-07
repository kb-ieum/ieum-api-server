package com.kbieum.backend.nlu.postprocess;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * STT 원문에 용어사전 정규화(1단계) → 금액·날짜·시각 정규화(2단계)를 순서대로 적용한다.
 * 치환 이력은 애플리케이션 로그로만 남는다(package-info: 소유 테이블 없음) —
 * docs/backend/04-conversation-pipeline.md 2-7절.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SttPostprocessor {

    private final TermNormalizer termNormalizer = new TermNormalizer();
    private final AmountNormalizer amountNormalizer = new AmountNormalizer();
    private final DateTimeNormalizer dateTimeNormalizer;

    public PostprocessResult postprocess(String rawText) {
        StringBuilder text = new StringBuilder(rawText);
        List<Normalization> normalizations = new ArrayList<>();

        normalizations.addAll(termNormalizer.normalize(text));
        normalizations.addAll(amountNormalizer.normalize(text));
        normalizations.addAll(dateTimeNormalizer.normalize(text));

        String normalizedText = text.toString();
        if (!normalizations.isEmpty()) {
            log.info("STT 후처리 치환 {}건: raw=\"{}\" normalized=\"{}\" changes={}",
                    normalizations.size(), rawText, normalizedText, normalizations);
        }
        return new PostprocessResult(normalizedText, rawText, normalizations);
    }
}

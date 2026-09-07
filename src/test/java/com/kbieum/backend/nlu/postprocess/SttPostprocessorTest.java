package com.kbieum.backend.nlu.postprocess;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/backend/04-conversation-pipeline.md 2절 표의 예시를 그대로 검증한다.
 * 기준 시각: 2026-09-07(월) 10:00 UTC (오늘 날짜와 동일하게 고정).
 */
class SttPostprocessorTest {

    // 2026-09-07은 월요일이다.
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-09-07T10:00:00Z"), ZoneOffset.UTC);

    private final SttPostprocessor postprocessor = new SttPostprocessor(new DateTimeNormalizer(FIXED_CLOCK));

    // ── 2-2절: 용어사전 ───────────────────────────────────────────────
    @Test
    void normalizesFinancialTermVariants() {
        assertThat(postprocessor.postprocess("통장 재발금 하고 싶어요").normalizedText()).isEqualTo("통장 재발급 하고 싶어요");
        assertThat(postprocessor.postprocess("공가금 내야 돼").normalizedText()).isEqualTo("공과금 내야 돼");
        assertThat(postprocessor.postprocess("자동이채 등록해줘").normalizedText()).isEqualTo("자동이체 등록해줘");
        assertThat(postprocessor.postprocess("케이비 앱이야").normalizedText()).isEqualTo("국민은행 앱이야");
        assertThat(postprocessor.postprocess("저기 금 들고 싶어").normalizedText()).isEqualTo("적금 들고 싶어");
        assertThat(postprocessor.postprocess("이채 좀 해줘").normalizedText()).isEqualTo("이체 좀 해줘");
    }

    @Test
    void doesNotOverSubstituteOrdinaryWords() {
        // "금방 갈게"가 "금액"류 용어로 잘못 치환되면 안 된다.
        PostprocessResult result = postprocessor.postprocess("금방 갈게요");

        assertThat(result.normalizedText()).isEqualTo("금방 갈게요");
        assertThat(result.normalizations()).isEmpty();
    }

    // ── 2-4절: 금액 ───────────────────────────────────────────────────
    @Test
    void normalizesAmounts() {
        assertThat(amount("오만원 보내줘")).isEqualTo(50_000L);
        assertThat(amount("5만원 보내줘")).isEqualTo(50_000L);
        assertThat(amount("오만 원 보내줘")).isEqualTo(50_000L);
        assertThat(amount("50,000원 보내줘")).isEqualTo(50_000L);
        assertThat(amount("삼십만원 보내줘")).isEqualTo(300_000L);
        assertThat(amount("만원짜리 다섯 장 뽑아줘")).isEqualTo(50_000L);
        assertThat(amount("십오만 삼천원 보내줘")).isEqualTo(153_000L);
        assertThat(amount("통장에 오십만 있어요")).isEqualTo(500_000L);
    }

    private Long amount(String rawText) {
        String normalized = postprocessor.postprocess(rawText).normalizedText();
        return java.util.regex.Pattern.compile("\\d+").matcher(normalized).results()
                .map(m -> Long.parseLong(m.group()))
                .findFirst()
                .orElse(null);
    }

    // ── 2-4절: 날짜·시각 ──────────────────────────────────────────────
    @Test
    void normalizesWeekday() {
        // 기준일 2026-09-07(월) 기준 가장 가까운 미래 화요일 = 09-08.
        assertThat(postprocessor.postprocess("화요일에 갈게요").normalizedText()).contains("2026-09-08");
    }

    @Test
    void normalizesNextWeekWeekday() {
        // 다음 주 수요일 = 다음 주(09-14 시작) 수요일 = 09-16.
        assertThat(postprocessor.postprocess("다음 주 수요일에 갈게요").normalizedText()).contains("2026-09-16");
    }

    @Test
    void normalizesRelativeDays() {
        assertThat(postprocessor.postprocess("모레 갈게요").normalizedText()).contains("2026-09-09");
        assertThat(postprocessor.postprocess("글피 갈게요").normalizedText()).contains("2026-09-10");
    }

    @Test
    void normalizesEndOfMonth() {
        assertThat(postprocessor.postprocess("이번 달 말까지 해줘").normalizedText()).contains("2026-09-30");
    }

    @Test
    void normalizesHourWithoutMeridiemAsPm() {
        assertThat(postprocessor.postprocess("3시에 만나요").normalizedText()).contains("15:00");
    }

    @Test
    void normalizesTimeOfDayWords() {
        assertThat(postprocessor.postprocess("아침에 전화해줘").normalizedText()).contains("09:00");
        assertThat(postprocessor.postprocess("점심 때 갈게요").normalizedText()).contains("12:00");
        assertThat(postprocessor.postprocess("저녁에 갈게요").normalizedText()).contains("18:00");
    }

    // ── 2-7절: 출력 형태 ──────────────────────────────────────────────
    @Test
    void keepsRawTextAlongsideNormalizedText() {
        PostprocessResult result = postprocessor.postprocess("오만원 보내줘");

        assertThat(result.rawText()).isEqualTo("오만원 보내줘");
        assertThat(result.normalizedText()).isEqualTo("50000원 보내줘");
        assertThat(result.normalizations()).hasSize(1);
    }

    @Test
    void leavesTimeFieldEmptyWhenNoTimeMentioned() {
        // "시각이 없으면 비워둔다" — 시각 표현이 없으면 아무것도 치환하지 않는다.
        PostprocessResult result = postprocessor.postprocess("계좌 잔액 알려줘");

        assertThat(result.normalizedText()).isEqualTo(result.rawText());
        assertThat(result.normalizations()).isEmpty();
    }
}

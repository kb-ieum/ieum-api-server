package com.kbieum.backend.nlu.llm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code app.llm.*} — ieum-spec/shared/07-constants.md 6절과 1:1. application.yaml에 값이 있다. */
@ConfigurationProperties("app.llm")
public record LlmProperties(
        /** 턴당 1회 호출의 타임아웃. */
        Duration timeout,
        /** 실패 시 재시도 횟수 — 최초 1회 + 이 값만큼 재시도. */
        int maxRetries,
        /** 프롬프트에 넣는 최근 대화 턴 수. */
        int recentTurns,
        /**
         * ★ 폐기 기준이 아니다 — 이 값 이상이면 확정적 발화(바로 확인 화면),
         * 미만이면 막연한 발화 분기(되물음)로 <b>확인 방식만</b> 가른다
         * (docs/backend/04-conversation-pipeline.md 3-6절).
         */
        double confidenceThreshold
) {
}

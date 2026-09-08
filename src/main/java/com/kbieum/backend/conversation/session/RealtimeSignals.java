package com.kbieum.backend.conversation.session;

/**
 * {@code Session.realtime_signals} — ERD 문서의 {@code REALTIME_SIGNAL_LOG}.
 * docs/backend/03-database.md 7절. 세션 스코프라 세션 종료 시 폐기되고, 정적 프로필로
 * 승격하지 않는다(CHN-02 개인화 점수의 "보호자 개입" 배점과는 별개 — ieum-spec/shared/07-constants.md 3절).
 */
public record RealtimeSignals(int retryCount, int confusionCount, int helpCount) {

    public static RealtimeSignals zero() {
        return new RealtimeSignals(0, 0, 0);
    }

    public RealtimeSignals incrementRetry() {
        return new RealtimeSignals(retryCount + 1, confusionCount, helpCount);
    }

    public RealtimeSignals addRetries(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("재시도 횟수는 음수일 수 없습니다");
        }
        return new RealtimeSignals(retryCount + count, confusionCount, helpCount);
    }

    public RealtimeSignals incrementConfusion() {
        return new RealtimeSignals(retryCount, confusionCount + 1, helpCount);
    }

    public RealtimeSignals incrementHelp() {
        return new RealtimeSignals(retryCount, confusionCount, helpCount + 1);
    }
}

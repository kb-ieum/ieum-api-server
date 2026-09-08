package com.kbieum.backend.contract.port;

import java.util.Optional;

/**
 * {@code channel} 모듈(레인 B)이 구현하는 CHN-01/02 통합 판정 경계.
 * 대화 모듈은 채널의 마스터·점수 계산 구현을 알지 않고 이 포트만 호출한다.
 */
public interface ChannelEvaluationPort {

    Optional<Evaluation> evaluate(Request request);

    record Request(
            String taskInstanceId,
            int retryCount,
            int confusionCount,
            int helpCount,
            boolean continueRemotely
    ) {
        public Request {
            if (taskInstanceId == null || taskInstanceId.isBlank()) {
                throw new IllegalArgumentException("taskInstanceId가 필요합니다");
            }
            if (retryCount < 0 || confusionCount < 0 || helpCount < 0) {
                throw new IllegalArgumentException("실시간 신호 횟수는 음수일 수 없습니다");
            }
        }
    }

    /** LIFE·안내·이미 대면인 단계는 empty를 반환한다. */
    record Evaluation(double score, boolean suggestInPerson, String taskSummary) {
    }
}

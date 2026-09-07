package com.kbieum.backend.channel.rule;

import java.util.Optional;
import org.springframework.stereotype.Component;

/** CHN-02 계산부. 정적 프로필 집계와 인스턴스별 재제안 억제 플래그 저장은 호출자 책임이다. */
@Component
public class ChannelScoreEvaluator {
    private static final double MIN_SCORE = 0;
    private static final double MAX_SCORE = 100;
    private static final double MAX_STATIC_PROFILE_SCORE = 70;
    private final ChannelScoreProperties properties;

    public ChannelScoreEvaluator(ChannelScoreProperties properties) { this.properties = properties; }

    public record Signals(int retry, int confusion, int help) {
        public Signals {
            if (retry < 0 || confusion < 0 || help < 0) throw new IllegalArgumentException("신호 횟수는 음수일 수 없습니다");
        }
    }
    public record Evaluation(double score, boolean suggestInPerson) {}

    /** LIFE·안내는 빈 plan, 이미 대면인 단계는 빈 결과. 전환은 제안만 하며 실행 상태를 바꾸지 않는다. */
    public Optional<Evaluation> evaluate(Optional<ChannelPlan> plan, String currentStepId,
                                         double staticProfileScore, Signals signals, boolean continueRemotely) {
        if (plan.isEmpty()) return Optional.empty();
        var current = plan.get().steps().stream().filter(step -> step.step().id().equals(currentStepId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("업무에 없는 단계입니다"));
        if (current.channel() == ChannelPlan.Channel.IN_PERSON) return Optional.empty();
        if (!Double.isFinite(staticProfileScore)
                || staticProfileScore < MIN_SCORE
                || staticProfileScore > MAX_STATIC_PROFILE_SCORE) {
            throw new IllegalArgumentException("정적 프로필 점수 범위를 벗어났습니다");
        }
        double raw = properties.baseScore() + staticProfileScore
                - signals.retry() * properties.retryPenalty()
                - signals.confusion() * properties.confusionPenalty()
                - signals.help() * properties.helpPenalty()
                - plan.get().difficulty() * properties.difficultyFactor();
        double score = Math.clamp(raw, MIN_SCORE, MAX_SCORE);
        return Optional.of(new Evaluation(score, score < properties.threshold() && !continueRemotely));
    }
}

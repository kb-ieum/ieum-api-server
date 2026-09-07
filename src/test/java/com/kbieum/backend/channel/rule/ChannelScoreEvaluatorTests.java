package com.kbieum.backend.channel.rule;

import static com.kbieum.backend.channel.rule.ChannelTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import com.kbieum.backend.channel.master.ChannelTask;
import com.kbieum.backend.channel.master.ChannelTask.Domain;
import com.kbieum.backend.channel.rule.ChannelScoreEvaluator.Signals;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ChannelScoreEvaluatorTests {
    private final ChannelScoreEvaluator evaluator = new ChannelScoreEvaluator(Binder.get(environment())
            .bind("app.channel", ChannelScoreProperties.class).orElseThrow(IllegalStateException::new));
    private final Optional<ChannelPlan> transferPlan = rules().evaluate(transfer());

    @ParameterizedTest
    @CsvSource({"65,86", "40,61", "37,58"})
    void 집계된_정적점수로_송금_시작점수를_계산한다(double profile, double expected) {
        // 원시 페르소나 이력의 집계 테스트가 아니다. 집계 어댑터는 후속 구현이다.
        assertThat(evaluator.evaluate(transferPlan, "transfer", profile, new Signals(0, 0, 0), false)
                .orElseThrow().score()).isEqualTo(expected);
    }

    @Test
    void 재시도와_혼란이_누적되면_47점에서_전환을_제안한다() {
        var result = evaluator.evaluate(transferPlan, "transfer", 40, new Signals(1, 1, 0), false).orElseThrow();
        assertThat(result.score()).isEqualTo(47);
        assertThat(result.suggestInPerson()).isTrue();
    }

    @Test
    void 임계값_55는_제안하지않고_그미만만_제안한다() {
        assertThat(evaluator.evaluate(transferPlan, "transfer", 40, new Signals(1, 0, 0), false)
                .orElseThrow()).isEqualTo(new ChannelScoreEvaluator.Evaluation(55, false));
        assertThat(evaluator.evaluate(transferPlan, "transfer", 40, new Signals(0, 0, 1), false)
                .orElseThrow()).isEqualTo(new ChannelScoreEvaluator.Evaluation(53, true));
    }

    @Test
    void 계속해보기를_고르면_같은업무에_재제안하지않는다() {
        assertThat(evaluator.evaluate(transferPlan, "transfer", 40, new Signals(1, 1, 1), true)
                .orElseThrow().suggestInPerson()).isFalse();
    }

    @Test
    void 점수는_하한과_상한을_넘지않는다() {
        assertThat(evaluator.evaluate(transferPlan, "transfer", 0, new Signals(Integer.MAX_VALUE, 1, 1), false)
                .orElseThrow().score()).isZero();
        var tuned = new ChannelScoreEvaluator(new ChannelScoreProperties(40, 55, 6, 8, 8, 1.5, 0, 100, 70));
        assertThat(tuned.evaluate(transferPlan, "transfer", 70, new Signals(0, 0, 0), false).orElseThrow().score()).isEqualTo(100);
    }

    @Test
    void 제외업무와_대면단계에는_점수도_제안도_없다() {
        assertThat(evaluator.evaluate(Optional.empty(), null, 0, new Signals(99, 99, 99), false)).isEmpty();
        var consultation = rules().evaluate(new ChannelTask("FR-S-FIN-09", Domain.FIN, transfer().steps()));
        assertThat(evaluator.evaluate(consultation, "transfer", 0, new Signals(99, 99, 99), false)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1, 71, Double.NaN, Double.POSITIVE_INFINITY})
    void 잘못된_정적점수는_보정하지않고_거부한다(double value) {
        assertThatIllegalArgumentException().isThrownBy(() -> evaluator.evaluate(transferPlan, "transfer", value, new Signals(0, 0, 0), false));
    }

    @Test
    void 음수신호와_잘못된_단계를_거부한다() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Signals(-1, 0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> evaluator.evaluate(transferPlan, "unknown", 40, new Signals(0, 0, 0), false));
    }
}

package com.kbieum.backend.channel.rule;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ChannelScoreConfigurationTests {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> ChannelTestFixtures.environment().getPropertySources()
                    .forEach(source -> context.getEnvironment().getPropertySources().addLast(source)))
            .withUserConfiguration(ChannelScoreConfiguration.class, ChannelScoreEvaluator.class);

    @Test
    void 재시도_감점_설정이_실제_계산에_반영된다() {
        runner.withPropertyValues("app.channel.retry-penalty=10").run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(ChannelScoreEvaluator.class);
            var plan = ChannelTestFixtures.rules().evaluate(ChannelTestFixtures.transfer());
            var result = context.getBean(ChannelScoreEvaluator.class).evaluate(plan, "transfer", 40,
                    new ChannelScoreEvaluator.Signals(1, 0, 0), false).orElseThrow();
            assertThat(result.score()).isEqualTo(51);
            assertThat(result.suggestInPerson()).isTrue();
        });
    }

    @Test
    void 잘못된_점수설정은_기동시에_발견한다() {
        runner.withPropertyValues("app.channel.threshold=101")
                .run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("app.channel.retry-penalty=-1")
                .run(context -> assertThat(context).hasFailed());
    }
}

package com.kbieum.backend.channel.rule;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ChannelRuleConfigurationTests {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> ChannelTestFixtures.environment().getPropertySources()
                    .forEach(source -> context.getEnvironment().getPropertySources().addLast(source)))
            .withUserConfiguration(ChannelRuleConfiguration.class, ChannelRuleEvaluator.class);

    @Test
    void 실제_yaml이_빈에_연결되고_필드가중치_변경이_계산에_반영된다() {
        runner.withPropertyValues("app.channel.difficulty.field-weights.money=4").run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(ChannelRuleEvaluator.class);
            var plan = context.getBean(ChannelRuleEvaluator.class).evaluate(ChannelTestFixtures.transfer());
            assertThat(plan.orElseThrow().difficulty()).isEqualTo(9);
        });
    }

    @Test
    void 잘못된_설정은_기동시에_발견한다() {
        runner.withPropertyValues("app.channel.difficulty.field-weights.money=-1")
                .run(context -> assertThat(context).hasFailed());
    }
}

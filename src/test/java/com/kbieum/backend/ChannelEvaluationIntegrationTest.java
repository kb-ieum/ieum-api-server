package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ChannelEvaluationIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ChannelEvaluationPort channelEvaluationPort;

    @Test
    void 마스터와_개인화시드를_읽어_송금업무를_판정한다() {
        jdbcTemplate.update("""
                INSERT INTO task_instance
                    (instance_id, user_id, task_type_id, status, created_at, current_step_id)
                VALUES ('ti_channel_eval', 'us_demo_b', 'FR-S-FIN-04',
                        'in_progress', CURRENT_TIMESTAMP, 'st_fin_04_1')
                """);

        var initial = channelEvaluationPort.evaluate(
                new ChannelEvaluationPort.Request("ti_channel_eval", 0, 0, 0, false)).orElseThrow();
        var signaled = channelEvaluationPort.evaluate(
                new ChannelEvaluationPort.Request("ti_channel_eval", 1, 1, 0, false)).orElseThrow();

        assertThat(initial.score()).isCloseTo(66.4, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(initial.suggestInPerson()).isFalse();
        assertThat(signaled.score()).isCloseTo(52.4, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(signaled.suggestInPerson()).isTrue();
    }
}

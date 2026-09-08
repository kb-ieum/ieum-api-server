package com.kbieum.backend.channel.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.channel.master.ChannelEvaluationRepository;
import com.kbieum.backend.channel.master.ChannelTask.Domain;
import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ChannelEvaluationAdapterTest {

    private final ChannelEvaluationRepository repository = mock(ChannelEvaluationRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-09-08T00:00:00Z"), ZoneOffset.UTC);
    private final ChannelScoreEvaluator scoreEvaluator = new ChannelScoreEvaluator(
            new ChannelScoreProperties(30, 55, 6, 8, 8, 1.5));
    private final ChannelEvaluationAdapter adapter = new ChannelEvaluationAdapter(
            repository, scoreEvaluator, clock, 22, 10);

    @Test
    void 원시프로필값은_명세의_비례산식으로_계산한다() {
        var context = new ChannelEvaluationRepository.EvaluationContext(
                "us_demo_b", "FR-S-FIN-04", "transfer", Domain.FIN, "송금");
        when(repository.findContext("ti_1")).thenReturn(context);
        when(repository.findTask(context)).thenReturn(ChannelTestFixtures.transfer());
        when(repository.findProfile("us_demo_b", "FR-S-FIN-04")).thenReturn(
                new ChannelEvaluationRepository.Profile(
                        new ChannelEvaluationRepository.ProfileBase(LocalDate.of(2026, 7, 10), 9, 4),
                        0.60));

        var initial = adapter.evaluate(new ChannelEvaluationPort.Request("ti_1", 0, 0, 0, false))
                .orElseThrow();
        var signaled = adapter.evaluate(new ChannelEvaluationPort.Request("ti_1", 1, 1, 0, false))
                .orElseThrow();

        assertThat(initial.score()).isCloseTo(66.4, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(initial.suggestInPerson()).isFalse();
        assertThat(signaled.score()).isCloseTo(52.4, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(signaled.suggestInPerson()).isTrue();
    }

    @Test
    void 계속진행을_선택한_업무는_점수가_낮아도_재제안하지_않는다() {
        var context = new ChannelEvaluationRepository.EvaluationContext(
                "us_demo_b", "FR-S-FIN-04", "transfer", Domain.FIN, "송금");
        when(repository.findContext("ti_1")).thenReturn(context);
        when(repository.findTask(any())).thenReturn(ChannelTestFixtures.transfer());
        when(repository.findProfile("us_demo_b", "FR-S-FIN-04")).thenReturn(
                new ChannelEvaluationRepository.Profile(null, 0.0));

        var result = adapter.evaluate(new ChannelEvaluationPort.Request("ti_1", 1, 1, 0, true))
                .orElseThrow();

        assertThat(result.score()).isLessThan(55);
        assertThat(result.suggestInPerson()).isFalse();
    }
}

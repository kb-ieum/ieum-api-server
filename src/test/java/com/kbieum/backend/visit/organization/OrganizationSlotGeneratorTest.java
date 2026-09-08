package com.kbieum.backend.visit.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class OrganizationSlotGeneratorTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void 월요일을_0으로_보고_점심을_제외한_하루_12칸을_생성한다() {
        OrganizationSlotGenerationRepository repository = mock(OrganizationSlotGenerationRepository.class);
        WeeklyScheduleTemplate monday = new WeeklyScheduleTemplate(
                "ws_mon", "org_1", 0, LocalTime.of(9, 0), LocalTime.of(16, 0), 30, 2);
        when(repository.findWeeklySchedules()).thenReturn(List.of(monday));
        when(repository.insertIfAbsent(any(), any(), any(), any(), any())).thenReturn(true);
        OrganizationSlotGenerator generator = generator(repository, 1);

        int inserted = generator.generateFrom(LocalDate.of(2026, 9, 7));

        assertThat(inserted).isEqualTo(12);
        ArgumentCaptor<LocalTime> starts = ArgumentCaptor.forClass(LocalTime.class);
        verify(repository, times(12)).insertIfAbsent(
                any(), any(), any(), starts.capture(), any());
        assertThat(starts.getAllValues())
                .startsWith(LocalTime.of(9, 0), LocalTime.of(9, 30))
                .doesNotContain(LocalTime.of(12, 0), LocalTime.of(12, 30))
                .endsWith(LocalTime.of(15, 0), LocalTime.of(15, 30));
    }

    @Test
    void 잘못된_주간일정은_슬롯을_만들지_않고_실패한다() {
        OrganizationSlotGenerationRepository repository = mock(OrganizationSlotGenerationRepository.class);
        WeeklyScheduleTemplate invalid = new WeeklyScheduleTemplate(
                "ws_invalid", "org_1", 0, LocalTime.of(16, 0), LocalTime.of(9, 0), 30, 2);
        when(repository.findWeeklySchedules()).thenReturn(List.of(invalid));
        OrganizationSlotGenerator generator = generator(repository, 1);

        assertThatThrownBy(() -> generator.generateFrom(LocalDate.of(2026, 9, 7)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ws_invalid");
    }

    private static OrganizationSlotGenerator generator(
            OrganizationSlotGenerationRepository repository, int weeks) {
        return new OrganizationSlotGenerator(
                repository,
                Clock.systemUTC(),
                weeks,
                SEOUL,
                LocalTime.of(12, 0),
                LocalTime.of(13, 0));
    }
}

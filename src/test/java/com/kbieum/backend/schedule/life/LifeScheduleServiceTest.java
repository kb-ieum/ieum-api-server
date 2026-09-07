package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.TextNode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class LifeScheduleServiceTest {

    @Mock
    private LifeScheduleRepository repository;

    private LifeScheduleService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2099-09-08T00:00:00Z"), ZoneOffset.UTC);
        service = new LifeScheduleService(repository, clock);
        ReflectionTestUtils.setField(service, "dailySendAt", LocalTime.of(9, 0));
        ReflectionTestUtils.setField(service, "financialLeadDays", 1L);
    }

    @Test
    void from을_생략하면_서울의_오늘부터_다가오는일정을_조회한다() {
        LifeSchedule hospital = schedule(
                "sc_1", "병원", "병원", LocalDate.of(2099, 9, 15), null, "manual", false);
        when(repository.findAll("user_1", LocalDate.of(2099, 9, 8)))
                .thenReturn(List.of(hospital));

        ScheduleResponse.ListResponse response = service.findAll("user_1", null);

        assertThat(response.schedules()).singleElement().satisfies(item -> {
            assertThat(item.eventTime()).isNull();
            assertThat(item.eventDatetimeDisplay()).isEqualTo("9월 15일 (화)");
            assertThat(item.notification().scheduledAt())
                    .isEqualTo(OffsetDateTime.parse("2099-09-15T09:00:00+09:00"));
        });
    }

    @Test
    void 금융일정은_하루전_오전아홉시를_대표알림으로_응답한다() {
        LifeSchedule card = schedule(
                "sc_2", "카드값 결제일", "카드값", LocalDate.of(2099, 9, 15), null, "auto", false);
        when(repository.findById("user_1", "sc_2")).thenReturn(card);

        ScheduleResponse.Detail response = service.findOne("user_1", "sc_2");

        assertThat(response.notification().scheduledAt())
                .isEqualTo(OffsetDateTime.parse("2099-09-14T09:00:00+09:00"));
        assertThat(response.createdAt())
                .isEqualTo(OffsetDateTime.parse("2099-09-08T09:00:00+09:00"));
    }

    @Test
    void 자동감지일정을_수정하면_수동으로바꾸고_명시적_null로_시각을지운다() {
        LifeSchedule current = schedule(
                "sc_3", "카드값 결제일", "카드값", LocalDate.of(2099, 9, 15),
                LocalTime.of(15, 0), "auto", false);
        LifeSchedule updated = schedule(
                "sc_3", "카드 결제", "카드값", LocalDate.of(2099, 9, 15),
                null, "manual", false);
        when(repository.findById("user_1", "sc_3")).thenReturn(current);
        when(repository.update("user_1", "sc_3", "카드 결제", "카드값",
                LocalDate.of(2099, 9, 15), null, null)).thenReturn(updated);

        ScheduleResponse.Detail response = service.update(
                "user_1", "sc_3",
                new SchedulePatchRequest("카드 결제", null, null, NullNode.getInstance(), null));

        assertThat(response.source()).isEqualTo("manual");
        assertThat(response.eventTime()).isNull();
    }

    @Test
    void 일정시각을_HH_mm_형식으로_수정한다() {
        LifeSchedule current = schedule(
                "sc_4", "병원", "병원", LocalDate.of(2099, 9, 15), null, "manual", false);
        LifeSchedule updated = schedule(
                "sc_4", "병원", "병원", LocalDate.of(2099, 9, 15),
                LocalTime.of(15, 30), "manual", false);
        when(repository.findById("user_1", "sc_4")).thenReturn(current);
        when(repository.update("user_1", "sc_4", "병원", "병원",
                LocalDate.of(2099, 9, 15), LocalTime.of(15, 30), null)).thenReturn(updated);

        ScheduleResponse.Detail response = service.update(
                "user_1", "sc_4",
                new SchedulePatchRequest(null, null, null, TextNode.valueOf("15:30"), null));

        assertThat(response.eventTime()).isEqualTo("15:30");
        assertThat(response.eventDatetimeDisplay()).isEqualTo("9월 15일 (화) 오후 3시 30분");
    }

    @Test
    void 일정삭제를_저장소에_위임한다() {
        service.delete("user_1", "sc_1");

        verify(repository).delete("user_1", "sc_1");
    }

    private static LifeSchedule schedule(
            String id,
            String title,
            String category,
            LocalDate date,
            LocalTime time,
            String source,
            boolean notificationSent
    ) {
        return new LifeSchedule(
                id, "user_1", category, title, date, time, source,
                null, null, OffsetDateTime.parse("2099-09-08T00:00:00Z"), notificationSent);
    }
}

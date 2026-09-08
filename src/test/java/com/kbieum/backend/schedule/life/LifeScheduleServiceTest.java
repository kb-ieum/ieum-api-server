package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.AddressPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.StringNode;

@ExtendWith(MockitoExtension.class)
class LifeScheduleServiceTest {

    @Mock
    private LifeScheduleRepository repository;

    @Mock
    private AddressPort addressPort;

    private LifeScheduleService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2099-09-08T00:00:00Z"), ZoneOffset.UTC);
        service = new LifeScheduleService(repository, addressPort, clock);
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
                new SchedulePatchRequest(null, null, null, StringNode.valueOf("15:30"), null));

        assertThat(response.eventTime()).isEqualTo("15:30");
        assertThat(response.eventDatetimeDisplay()).isEqualTo("9월 15일 (화) 오후 3시 30분");
    }

    @Test
    void 일정삭제를_저장소에_위임한다() {
        service.delete("user_1", "sc_1");

        verify(repository).delete("user_1", "sc_1");
    }

    @Test
    void 일정에_연결된_주소를_응답한다() {
        LifeSchedule hospital = schedule(
                "sc_5", "병원", "병원", LocalDate.of(2099, 9, 15), null,
                "manual", false, "ad_hospital");
        when(repository.findById("user_1", "sc_5")).thenReturn(hospital);
        when(addressPort.findById("ad_hospital")).thenReturn(Optional.of(
                new AddressPort.AddressView(
                        "ad_hospital", "○○정형외과", 37.5012, 127.0396)));

        ScheduleResponse.Detail response = service.findOne("user_1", "sc_5");

        assertThat(response.address()).isEqualTo(new ScheduleResponse.Address(
                "ad_hospital", "○○정형외과", 37.5012, 127.0396));
    }

    @Test
    void 일정장소를_address_id로_수정한다() {
        LifeSchedule current = schedule(
                "sc_6", "병원", "병원", LocalDate.of(2099, 9, 15), null,
                "manual", false);
        LifeSchedule updated = schedule(
                "sc_6", "병원", "병원", LocalDate.of(2099, 9, 15), null,
                "manual", false, "ad_hospital");
        when(repository.findById("user_1", "sc_6")).thenReturn(current);
        when(addressPort.findById("ad_hospital")).thenReturn(Optional.of(
                new AddressPort.AddressView(
                        "ad_hospital", "○○정형외과", 37.5012, 127.0396)));
        when(repository.update("user_1", "sc_6", "병원", "병원",
                LocalDate.of(2099, 9, 15), null, "ad_hospital")).thenReturn(updated);

        ScheduleResponse.Detail response = service.update(
                "user_1", "sc_6",
                new SchedulePatchRequest(
                        null, null, null, null, StringNode.valueOf("ad_hospital")));

        assertThat(response.address().addressId()).isEqualTo("ad_hospital");
    }

    @Test
    void 명시적_null로_일정장소를_지운다() {
        LifeSchedule current = schedule(
                "sc_7", "병원", "병원", LocalDate.of(2099, 9, 15), null,
                "manual", false, "ad_hospital");
        LifeSchedule updated = schedule(
                "sc_7", "병원", "병원", LocalDate.of(2099, 9, 15), null,
                "manual", false);
        when(repository.findById("user_1", "sc_7")).thenReturn(current);
        when(repository.update("user_1", "sc_7", "병원", "병원",
                LocalDate.of(2099, 9, 15), null, null)).thenReturn(updated);

        ScheduleResponse.Detail response = service.update(
                "user_1", "sc_7",
                new SchedulePatchRequest(null, null, null, null, NullNode.getInstance()));

        assertThat(response.address()).isNull();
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
        return schedule(id, title, category, date, time, source, notificationSent, null);
    }

    private static LifeSchedule schedule(
            String id,
            String title,
            String category,
            LocalDate date,
            LocalTime time,
            String source,
            boolean notificationSent,
            String addressId
    ) {
        return new LifeSchedule(
                id, "user_1", category, title, date, time, source,
                null, addressId, OffsetDateTime.parse("2099-09-08T00:00:00Z"), notificationSent);
    }
}

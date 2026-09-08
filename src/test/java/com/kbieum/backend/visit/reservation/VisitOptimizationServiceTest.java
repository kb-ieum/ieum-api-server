package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.SchedulePort;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import com.kbieum.backend.visit.organization.SlotAvailabilityService;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VisitOptimizationServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 15);

    @Mock
    private SchedulePort schedulePort;
    @Mock
    private ReservationQueryRepository repository;
    @Mock
    private ReservationDraftService draftService;

    private VisitOptimizationService service;

    @BeforeEach
    void setUp() {
        service = new VisitOptimizationService(
                schedulePort, repository, new SlotAvailabilityService(), draftService,
                30, 4, 1_500, 30);
    }

    @Test
    void 시각없는_일정은_더가까운_지점의_마지막_연속슬롯으로_최적화한다() {
        ReservationDraft current = draft("auto_nearest");
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(current));
        when(schedulePort.findWithAddressOn("user_1", DATE)).thenReturn(List.of(
                new SchedulePort.ScheduleView(
                        "sc_hospital", "하나로내과", DATE, null, 37.0, 127.0)));
        var currentOrg = organization("org_current", 37.02, 127.02);
        var nearOrg = organization("org_near", 37.001, 127.001);
        when(repository.findOrganizations()).thenReturn(List.of(currentOrg, nearOrg));
        when(repository.findSlotsFrom("org_near", DATE)).thenReturn(List.of(
                slot("sl_1500", "org_near", 15, 0),
                slot("sl_1530", "org_near", 15, 30)));
        when(draftService.applyOptimization(
                any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenAnswer(invocation -> current);

        service.optimize("user_1");

        ArgumentCaptor<OrganizationSlot> slot = ArgumentCaptor.forClass(OrganizationSlot.class);
        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(draftService).applyOptimization(
                org.mockito.ArgumentMatchers.eq("user_1"),
                org.mockito.ArgumentMatchers.eq(nearOrg),
                slot.capture(), reason.capture(), org.mockito.ArgumentMatchers.eq(true));
        assertThat(slot.getValue().slotId()).isEqualTo("sl_1530");
        assertThat(reason.getValue()).isEqualTo("화요일에 하나로내과 가시는 길에 있어서요");
    }

    @Test
    void 일정시각이_있으면_4시간안의_가장가까운_연속슬롯을_선택한다() {
        ReservationDraft current = draft("auto_nearest");
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(current));
        when(schedulePort.findWithAddressOn("user_1", DATE)).thenReturn(List.of(
                new SchedulePort.ScheduleView(
                        "sc_hospital", "병원", DATE, LocalTime.of(10, 20), 37.0, 127.0)));
        var nearOrg = organization("org_near", 37.001, 127.001);
        when(repository.findOrganizations()).thenReturn(List.of(nearOrg));
        when(repository.findSlotsFrom("org_near", DATE)).thenReturn(List.of(
                slot("sl_1000", "org_near", 10, 0),
                slot("sl_1030", "org_near", 10, 30)));
        when(draftService.applyOptimization(
                any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenAnswer(invocation -> current);

        service.optimize("user_1");

        ArgumentCaptor<OrganizationSlot> slot = ArgumentCaptor.forClass(OrganizationSlot.class);
        verify(draftService).applyOptimization(
                org.mockito.ArgumentMatchers.eq("user_1"), any(), slot.capture(), any(),
                org.mockito.ArgumentMatchers.eq(false));
        assertThat(slot.getValue().slotId()).isEqualTo("sl_1030");
    }

    @Test
    void 사용자가_선택한_초안은_일정으로_덮어쓰지않는다() {
        ReservationDraft selected = draft("user_selected");
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(selected));

        assertThat(service.optimize("user_1")).contains(selected);
        verify(schedulePort, never()).findWithAddressOn(any(), any());
        verify(draftService, never()).applyOptimization(any(), any(), any(), any(),
                org.mockito.ArgumentMatchers.anyBoolean());
    }

    private static ReservationDraft draft(String source) {
        return new ReservationDraft(
                "user_1", "cs_1", "ti_1", "pg_1", "FR-S-FIN-07", "통장 재발급",
                10, null, 36.9, 129.3,
                "org_current", "현재 지점", "현재 주소", 37.02, 127.02,
                10_000, "sl_current", OffsetDateTime.parse("2026-09-15T09:00:00+09:00"),
                source, null, false);
    }

    private static ReservationQueryRepository.OrganizationView organization(
            String orgId, double lat, double lng) {
        return new ReservationQueryRepository.OrganizationView(
                orgId, orgId, orgId + " 주소", lat, lng);
    }

    private static OrganizationSlot slot(String slotId, String orgId, int hour, int minute) {
        LocalTime start = LocalTime.of(hour, minute);
        return new OrganizationSlot(slotId, orgId, DATE, start, start.plusMinutes(30), 2);
    }
}

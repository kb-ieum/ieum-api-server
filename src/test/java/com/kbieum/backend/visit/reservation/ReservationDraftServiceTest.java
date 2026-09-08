package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.ReservationDraftPort.DraftView;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import com.kbieum.backend.visit.organization.SlotAvailabilityService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReservationDraftServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 15);

    @Mock
    private ReservationQueryRepository repository;

    private ReservationDraftService service;

    @BeforeEach
    void setUp() {
        service = new ReservationDraftService(
                repository,
                new SlotAvailabilityService(),
                Clock.fixed(Instant.parse("2026-09-08T00:00:00Z"), ZoneOffset.UTC)
        );
        ReflectionTestUtils.setField(service, "slotUnitMinutes", 30);
    }

    @Test
    void 거주지에서_가장_가까운_지점의_첫_연속슬롯으로_초안을_만든다() {
        when(repository.findDraftContext("ti_1", "pg_1"))
                .thenReturn(new ReservationQueryRepository.DraftContext(
                        "user_1", "cs_1", "FR-S-FIN-09", "대출 상담 예약", 45));
        var far = new ReservationQueryRepository.OrganizationView(
                "org_far", "먼 지점", "먼 주소", 37.5, 127.5);
        var near = new ReservationQueryRepository.OrganizationView(
                "org_near", "가까운 지점", "가까운 주소", 37.001, 127.001);
        when(repository.findOrganizations()).thenReturn(List.of(far, near));
        when(repository.findSlotsFrom("org_near", LocalDate.of(2026, 9, 8)))
                .thenReturn(List.of(slot("sl_1", "org_near", 9, 0, 2),
                        slot("sl_2", "org_near", 9, 30, 1)));

        DraftView draft = service.createFromHome(
                "cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0).orElseThrow();

        assertThat(draft.orgId()).isEqualTo("org_near");
        assertThat(draft.slotId()).isEqualTo("sl_1");
        assertThat(draft.source()).isEqualTo("auto_nearest");
        assertThat(service.get("cs_1")).isPresent();
    }

    @Test
    void 사용자가_고른_다른시간은_연속_N칸이_비어있을때만_초안에_반영한다() {
        prepareLoanDraft();
        OrganizationSlot selected = slot("sl_3", "org_1", 10, 0, 1);
        when(repository.findSlot("sl_3")).thenReturn(selected);
        when(repository.findSlotsFrom("org_1", DATE)).thenReturn(List.of(
                selected, slot("sl_4", "org_1", 10, 30, 1)));
        when(repository.findOrganization("org_1")).thenReturn(new ReservationQueryRepository.OrganizationView(
                "org_1", "울진지점", "울진 주소", 37.001, 127.001));

        ReservationDraft changed = service.changeSlot("user_1", "sl_3");

        assertThat(changed.slotId()).isEqualTo("sl_3");
        assertThat(changed.source()).isEqualTo("user_selected");
    }

    @Test
    void 같은_업무의_user_selected_초안은_자동생성을_다시_호출해도_유지한다() {
        when(repository.findDraftContext("ti_1", "pg_1"))
                .thenReturn(new ReservationQueryRepository.DraftContext(
                        "user_1", "cs_1", "FR-S-FIN-09", "대출 상담 예약", 45));
        var organization = new ReservationQueryRepository.OrganizationView(
                "org_1", "울진지점", "울진 주소", 37.001, 127.001);
        when(repository.findOrganizations()).thenReturn(List.of(organization));
        when(repository.findOrganization("org_1")).thenReturn(organization);
        when(repository.findSlotsFrom("org_1", LocalDate.of(2026, 9, 8)))
                .thenReturn(List.of(slot("sl_1", "org_1", 9, 0, 2),
                        slot("sl_2", "org_1", 9, 30, 2)));

        service.createFromHome("cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0).orElseThrow();
        ReservationDraft selected = service.changeOrganization("user_1", "org_1");
        DraftView repeated = service.createFromHome(
                "cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0).orElseThrow();

        assertThat(service.findByUser("user_1")).containsSame(selected);
        assertThat(repeated.orgId()).isEqualTo(selected.orgId());
        assertThat(repeated.slotId()).isEqualTo(selected.slotId());
        assertThat(repeated.source()).isEqualTo("user_selected");
        verify(repository, times(1)).findOrganizations();
    }

    @Test
    void 초안이_없어도_사용자가_고른_지점으로_초안을_만든다() {
        when(repository.findDraftContext("ti_1", "pg_1"))
                .thenReturn(new ReservationQueryRepository.DraftContext(
                        "user_1", "cs_1", "FR-S-FIN-09", "대출 상담 예약", 45));
        when(repository.findOrganization("org_1")).thenReturn(
                new ReservationQueryRepository.OrganizationView(
                        "org_1", "울진지점", "울진 주소", 37.001, 127.001));
        when(repository.findSlotsFrom("org_1", LocalDate.of(2026, 9, 8)))
                .thenReturn(List.of(slot("sl_1", "org_1", 9, 0, 2),
                        slot("sl_2", "org_1", 9, 30, 2)));

        ReservationDraft draft = service.selectOrganization(
                "user_1", "cs_1", "ti_1", new ProgressId("pg_1"),
                "org_1", 37.0, 127.0);

        assertThat(draft.orgId()).isEqualTo("org_1");
        assertThat(draft.slotId()).isEqualTo("sl_1");
        assertThat(draft.source()).isEqualTo("user_selected");
        assertThat(service.get("cs_1")).isPresent();
    }

    @Test
    void 사용자가_고른_시작슬롯의_뒤칸이_차있으면_초안을_바꾸지않는다() {
        prepareLoanDraft();
        OrganizationSlot selected = slot("sl_3", "org_1", 10, 0, 1);
        when(repository.findSlot("sl_3")).thenReturn(selected);
        when(repository.findSlotsFrom("org_1", DATE)).thenReturn(List.of(
                selected, slot("sl_4", "org_1", 10, 30, 0)));

        assertThatThrownBy(() -> service.changeSlot("user_1", "sl_3"))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
        assertThat(service.findByUser("user_1").orElseThrow().slotId()).isEqualTo("sl_1");
    }

    @Test
    void 방문최적화_결과를_초안에_반영한다() {
        prepareLoanDraft();
        var optimizedOrganization = new ReservationQueryRepository.OrganizationView(
                "org_near_hospital", "병원 인근 지점", "병원 인근 주소", 37.01, 127.01);
        OrganizationSlot optimizedSlot = slot("sl_optimized", "org_near_hospital", 15, 30, 2);

        ReservationDraft optimized = service.applyOptimization(
                "user_1", optimizedOrganization, optimizedSlot,
                "화요일에 병원 가시는 길에 있어서요", true);

        assertThat(optimized.orgId()).isEqualTo("org_near_hospital");
        assertThat(optimized.slotId()).isEqualTo("sl_optimized");
        assertThat(optimized.source()).isEqualTo("visit03_optimized");
        assertThat(optimized.optimizationReason()).isEqualTo("화요일에 병원 가시는 길에 있어서요");
        assertThat(optimized.timeEstimated()).isTrue();
    }

    private void prepareLoanDraft() {
        when(repository.findDraftContext("ti_1", "pg_1"))
                .thenReturn(new ReservationQueryRepository.DraftContext(
                        "user_1", "cs_1", "FR-S-FIN-09", "대출 상담 예약", 45));
        var org = new ReservationQueryRepository.OrganizationView(
                "org_1", "울진지점", "울진 주소", 37.001, 127.001);
        when(repository.findOrganizations()).thenReturn(List.of(org));
        when(repository.findSlotsFrom("org_1", LocalDate.of(2026, 9, 8)))
                .thenReturn(List.of(slot("sl_1", "org_1", 9, 0, 2),
                        slot("sl_2", "org_1", 9, 30, 2)));
        service.createFromHome("cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0).orElseThrow();
    }

    private static OrganizationSlot slot(String id, String orgId, int hour, int minute, int available) {
        LocalTime start = LocalTime.of(hour, minute);
        return new OrganizationSlot(id, orgId, DATE, start, start.plusMinutes(30), available);
    }
}

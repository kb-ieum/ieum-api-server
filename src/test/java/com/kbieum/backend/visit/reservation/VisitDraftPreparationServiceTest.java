package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.ReservationDraftPort.DraftView;
import com.kbieum.backend.contract.value.ProgressId;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VisitDraftPreparationServiceTest {

    @Mock
    private ReservationDraftService reservationDraftService;
    @Mock
    private VisitOptimizationService visitOptimizationService;

    private VisitDraftPreparationService service;

    @BeforeEach
    void setUp() {
        service = new VisitDraftPreparationService(reservationDraftService, visitOptimizationService);
    }

    @Test
    void 거주지_초안을_만든_직후_같은_사용자의_방문일정을_최적화한다() {
        ProgressId progressId = new ProgressId("pg_1");
        ReservationDraft automatic = draft("auto_nearest", "org_home", "sl_home", null);
        ReservationDraft optimized = draft(
                "visit03_optimized", "org_hospital", "sl_hospital", "병원 가시는 길에 있어서요");
        when(reservationDraftService.createFromHome(
                "cs_1", "ti_1", progressId, 36.9, 129.3)).thenReturn(Optional.of(view(automatic)));
        when(reservationDraftService.findBySession("cs_1")).thenReturn(Optional.of(automatic));
        when(visitOptimizationService.optimize("user_1")).thenReturn(Optional.of(optimized));

        Optional<ReservationDraft> result = service.prepare(
                "cs_1", "ti_1", progressId, 36.9, 129.3);

        assertThat(result).contains(optimized);
        verify(visitOptimizationService).optimize("user_1");
    }

    @Test
    void 모든_지점이_만석이면_최적화를_실행하지않고_초안없음을_반환한다() {
        ProgressId progressId = new ProgressId("pg_1");
        when(reservationDraftService.createFromHome(
                "cs_1", "ti_1", progressId, 36.9, 129.3)).thenReturn(Optional.empty());

        Optional<ReservationDraft> result = service.prepare(
                "cs_1", "ti_1", progressId, 36.9, 129.3);

        assertThat(result).isEmpty();
        verify(visitOptimizationService, never()).optimize("user_1");
    }

    @Test
    void 예약초안_포트의_거주지_생성도_최적화된_응답을_반환한다() {
        ProgressId progressId = new ProgressId("pg_1");
        ReservationDraft automatic = draft("auto_nearest", "org_home", "sl_home", null);
        ReservationDraft optimized = draft(
                "visit03_optimized", "org_hospital", "sl_hospital", "병원 가시는 길에 있어서요");
        when(reservationDraftService.createFromHome(
                "cs_1", "ti_1", progressId, 36.9, 129.3)).thenReturn(Optional.of(view(automatic)));
        when(reservationDraftService.findBySession("cs_1")).thenReturn(Optional.of(automatic));
        when(visitOptimizationService.optimize("user_1")).thenReturn(Optional.of(optimized));

        DraftView result = service.createFromHome(
                "cs_1", "ti_1", progressId, 36.9, 129.3).orElseThrow();

        assertThat(result.source()).isEqualTo("visit03_optimized");
        assertThat(result.orgId()).isEqualTo("org_hospital");
        verify(visitOptimizationService).optimize("user_1");
    }

    private static ReservationDraft draft(String source, String orgId, String slotId, String reason) {
        return new ReservationDraft(
                "user_1", "cs_1", "ti_1", "pg_1", "FR-S-FIN-09", "대출 상담 예약",
                45, null, 36.9, 129.3, orgId, orgId, orgId + " 주소", 37.0, 127.0,
                10_000, slotId, OffsetDateTime.parse("2026-09-15T09:00:00+09:00"),
                source, reason, false);
    }

   private static DraftView view(ReservationDraft draft) {
        return new DraftView(draft.taskInstanceId(), draft.stepProgressId(), draft.businessType(),
                draft.orgId(), draft.orgName(), draft.orgAddress(), draft.orgLat(), draft.orgLng(),
                draft.distanceM(), draft.slotId(), draft.visitDatetime(), draft.source(),
                draft.optimizationReason(), draft.timeEstimated(), draft.expectedDurationMin(),
                draft.receiptNumber());
   }
}

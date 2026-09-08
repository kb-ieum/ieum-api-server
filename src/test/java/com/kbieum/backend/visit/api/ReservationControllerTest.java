package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.visit.reservation.ReservationDraft;
import com.kbieum.backend.visit.reservation.ReservationDraftService;
import com.kbieum.backend.visit.reservation.ReservationQueryRepository;
import com.kbieum.backend.visit.reservation.ReservationService;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReservationControllerTest {

    @Mock
    private ReservationDraftService draftService;
    @Mock
    private ReservationService reservationService;
    @Mock
    private ReservationQueryRepository reservationQueryRepository;
    @Mock
    private AccountAccessAuthPort accountAccessAuthPort;

    @InjectMocks
    private ReservationController controller;

    @Test
    void 현재_사용자의_예약초안을_명세응답으로_반환한다() {
        authenticated();
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(draft()));

        ReservationDraftResponse response = controller.getDraft("Bearer access-token", "device_1");

        assertThat(response.draft().stepProgressId()).isEqualTo("pg_1");
        assertThat(response.draft().org().orgId()).isEqualTo("org_1");
        assertThat(response.draft().visitDatetimeDisplay()).isEqualTo("9월 15일 (화) 오후 3시 30분");
        assertThat(response.draft().preparation()).containsExactly("신분증");
    }

    @Test
    void 지점과_슬롯을_동시에_보내면_검증오류다() {
        assertThatThrownBy(() -> controller.patchDraft(
                "Bearer access-token", "device_1", new ReservationDraftPatchRequest("org_1", "sl_1")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void 예약확정은_202와_폴링정보를_반환한다() {
        authenticated();
        ReservationCreateRequest request = new ReservationCreateRequest("pg_1", "org_1", "sl_1");
        when(reservationService.confirm("user_1", "pg_1", "org_1", "sl_1"))
                .thenReturn(new ReservationAcceptedResponse("rq_1", 500));

        var response = controller.createReservation("Bearer access-token", "device_1", request);

        assertThat(response.getStatusCode().value()).isEqualTo(202);
        assertThat(response.getBody()).isEqualTo(new ReservationAcceptedResponse("rq_1", 500));
    }

    @Test
    void 확정예약과_예약미정_대면단계를_함께_반환한다() {
        authenticated();
        var reserved = new ReservationQueryRepository.ReservationListItem(
                "rs_1", "reserved", "FR-S-FIN-07", "통장 재발급",
                "org_1", "KB국민은행 울진지점", "울진 주소",
                OffsetDateTime.parse("2099-09-15T00:00:00Z"), false, null);
        var pending = new ReservationQueryRepository.PendingVisit(
                "ti_2", "pg_2", "FR-S-FIN-09", "대출 상담 예약");
        when(reservationQueryRepository.findReservations("user_1")).thenReturn(java.util.List.of(reserved));
        when(reservationQueryRepository.findPendingVisits("user_1")).thenReturn(java.util.List.of(pending));

        ReservationListResponse response = controller.getReservations("Bearer access-token", "device_1");

        assertThat(response.reservations()).singleElement()
                .extracting(ReservationListResponse.Reservation::reservationId).isEqualTo("rs_1");
        assertThat(response.reservations().getFirst().visitDatetime())
                .isEqualTo(OffsetDateTime.parse("2099-09-15T09:00:00+09:00"));
        assertThat(response.reservations().getFirst().visitDatetimeDisplay())
                .isEqualTo("9월 15일 (화) 오전 9시");
        assertThat(response.pendingVisits()).singleElement()
                .extracting(ReservationListResponse.PendingVisit::description)
                .isEqualTo("예약을 아직 안 잡으셨어요");
    }

    @Test
    void 예약취소는_202와_폴링정보를_반환한다() {
        authenticated();
        when(reservationService.cancel("user_1", "rs_1"))
                .thenReturn(new ReservationAcceptedResponse("rq_cancel", 500));

        var response = controller.cancelReservation("Bearer access-token", "device_1", "rs_1");

        assertThat(response.getStatusCode().value()).isEqualTo(202);
        assertThat(response.getBody()).isEqualTo(new ReservationAcceptedResponse("rq_cancel", 500));
    }

    private void authenticated() {
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");
    }



    private static ReservationDraft draft() {
        return new ReservationDraft(
                "user_1", "cs_1", "ti_1", "pg_1", "FR-S-FIN-07", "통장 재발급",
                10, null, 36.99, 129.39, "org_1", "KB국민은행 울진지점", "울진 주소",
                36.993, 129.402, 820, "sl_1",
                OffsetDateTime.parse("2026-09-15T15:30:00+09:00"),
                "auto_nearest", null, false
        );
    }
}

package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.visit.reservation.ReservationDraft;
import com.kbieum.backend.visit.reservation.ReservationDraftService;
import com.kbieum.backend.visit.reservation.ReservationService;
import java.security.Principal;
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

    @InjectMocks
    private ReservationController controller;

    private final Principal principal = () -> "user_1";

    @Test
    void 현재_사용자의_예약초안을_명세응답으로_반환한다() {
        when(draftService.findByUser("user_1")).thenReturn(Optional.of(draft()));

        ReservationDraftResponse response = controller.getDraft(principal);

        assertThat(response.draft().stepProgressId()).isEqualTo("pg_1");
        assertThat(response.draft().org().orgId()).isEqualTo("org_1");
        assertThat(response.draft().visitDatetimeDisplay()).isEqualTo("9월 15일 (화) 오후 3시 30분");
        assertThat(response.draft().preparation()).containsExactly("신분증");
    }

    @Test
    void 지점과_슬롯을_동시에_보내면_검증오류다() {
        assertThatThrownBy(() -> controller.patchDraft(
                principal, new ReservationDraftPatchRequest("org_1", "sl_1")))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void 예약확정은_202와_폴링정보를_반환한다() {
        ReservationCreateRequest request = new ReservationCreateRequest("pg_1", "org_1", "sl_1");
        when(reservationService.confirm("user_1", "pg_1", "org_1", "sl_1"))
                .thenReturn(new ReservationAcceptedResponse("rq_1", 500));

        var response = controller.createReservation(principal, request);

        assertThat(response.getStatusCode().value()).isEqualTo(202);
        assertThat(response.getBody()).isEqualTo(new ReservationAcceptedResponse("rq_1", 500));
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

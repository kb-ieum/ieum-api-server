package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.contract.value.StateId;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

class ConsultationReservationActionHandlerTest {

    private final HomeLocationPort homeLocationPort = mock(HomeLocationPort.class);
    private final ReservationDraftPort reservationDraftPort = mock(ReservationDraftPort.class);

    @ParameterizedTest
    @EnumSource(value = ActionId.class, names = {
            "FIN_08_CONSULT_PRODUCT", "FIN_09_CONSULT_LOAN", "FIN_10_CONSULT_GENERAL"
    })
    void 완전대면_상담은_거주지_기준_초안을_만든다(ActionId actionId) {
        when(homeLocationPort.findHome("us_1"))
                .thenReturn(Optional.of(new HomeLocationPort.HomeLocation(37.0, 127.0)));
        var draft = new ReservationDraftPort.DraftView(
                "ti_1", "pg_1", "FIN", "org_1", "국민은행 지점", "서울시 강남구",
                37.0, 127.0, 500, "sl_1", OffsetDateTime.parse("2026-09-10T09:00:00+09:00"),
                "auto_nearest", null, false, 15, null);
        when(reservationDraftPort.createFromHome(
                "cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0))
                .thenReturn(Optional.of(draft));
        var handler = new ConsultationReservationActionHandler(
                actionId, homeLocationPort, reservationDraftPort);

        ActionOutcome outcome = handler.complete(request());

        assertThat(handler.supports()).isEqualTo(actionId);
        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertThat(outcome.next().id()).isEqualTo(StateId.RESERVATION_DRAFT_READY.value());
        verify(reservationDraftPort).createFromHome(
                "cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0);
    }

    @Test
    void 거주지가_없으면_초안을_만들지_않고_실패한다() {
        when(homeLocationPort.findHome("us_1")).thenReturn(Optional.empty());
        var handler = new ConsultationReservationActionHandler(
                ActionId.FIN_09_CONSULT_LOAN, homeLocationPort, reservationDraftPort);

        ActionOutcome outcome = handler.complete(request());

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        assertThat(outcome.next()).isNull();
    }

    private static ActionRequest request() {
        return new ActionRequest(
                "us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), Map.of(), Map.of());
    }
}

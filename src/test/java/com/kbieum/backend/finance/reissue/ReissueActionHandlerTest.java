package com.kbieum.backend.finance.reissue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import org.junit.jupiter.api.Test;

class ReissueActionHandlerTest {
    private final HomeLocationPort homeLocationPort = mock(HomeLocationPort.class);
    private final ReservationDraftPort reservationDraftPort = mock(ReservationDraftPort.class);
    private final ReissueActionHandler handler =
            new ReissueActionHandler(homeLocationPort, reservationDraftPort);

    @Test
    void 집_좌표로_가까운_지점_초안을_만들고_RESERVATION_DRAFT_READY를_돌려준다() {
       when(homeLocationPort.findHome("us_1"))
               .thenReturn(Optional.of(new HomeLocationPort.HomeLocation(37.0, 127.0)));
        var draft = new ReservationDraftPort.DraftView("ti_1", "pg_1", "FR-S-FIN-07",
                "org_1", "○○지점", "서울 ○○구", 37.5, 127.0, 820, "sl_1",
                OffsetDateTime.parse("2026-09-10T09:00:00+09:00"), "auto_nearest", null, false, 10, null);
       when(reservationDraftPort.createFromHome("cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0))
               .thenReturn(Optional.of(draft));

        ActionOutcome outcome = handler.complete(request());

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertThat(outcome.next().id()).isEqualTo(StateId.RESERVATION_DRAFT_READY.value());
        verify(reservationDraftPort).createFromHome("cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0);
    }

    @Test
    void 집_주소가_없으면_실패로_안내한다() {
        when(homeLocationPort.findHome("us_1")).thenReturn(Optional.empty());

        ActionOutcome outcome = handler.complete(request());

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        assertThat(outcome.next()).isNull();
    }

    @Test
    void 예약_가능한_지점이_없으면_실패로_안내한다() {
        when(homeLocationPort.findHome("us_1"))
                .thenReturn(Optional.of(new HomeLocationPort.HomeLocation(37.0, 127.0)));
        when(reservationDraftPort.createFromHome("cs_1", "ti_1", new ProgressId("pg_1"), 37.0, 127.0))
                .thenReturn(Optional.empty());

        ActionOutcome outcome = handler.complete(request());

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
    }

    private static ActionRequest request() {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), Map.of(), Map.of());
    }
}

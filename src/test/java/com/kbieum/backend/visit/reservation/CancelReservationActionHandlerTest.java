package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CancelReservationActionHandlerTest {
    private final ReservationCommandRepository repository = mock(ReservationCommandRepository.class);
    private final TaskProgressPort taskProgressPort = mock(TaskProgressPort.class);
    private final CancelReservationActionHandler handler =
            new CancelReservationActionHandler(repository, taskProgressPort);

    @Test
    void 예약을_취소하고_슬롯을_복원한다() {
        when(repository.lockStatus("us_1", "rs_1")).thenReturn("reserved");

        ActionOutcome outcome = handler.complete(request(Map.of("reservation", "rs_1")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(repository).restoreAvailability("rs_1");
        verify(repository).markCancelled("rs_1");
        verify(taskProgressPort).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 예약필드가_없으면_되묻는다() {
        ActionOutcome outcome = handler.complete(request(Map.of()));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.AWAITING_INPUT);
        assertThat(outcome.missingFields()).containsExactly("reservation");
        verifyNoInteractions(taskProgressPort);
    }

    @Test
    void 이미_다녀온_예약은_취소할수없다() {
        when(repository.lockStatus("us_1", "rs_1")).thenReturn("completed");

        ActionOutcome outcome = handler.complete(request(Map.of("reservation", "rs_1")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        verifyNoInteractions(taskProgressPort);
    }

    @Test
    void 이미_취소된_예약은_슬롯을_다시_복원하지_않는다() {
        when(repository.lockStatus("us_1", "rs_1")).thenReturn("cancelled");

        ActionOutcome outcome = handler.complete(request(Map.of("reservation", "rs_1")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(repository, org.mockito.Mockito.never()).restoreAvailability(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void 없는_예약이면_실패로_안내한다() {
        when(repository.lockStatus("us_1", "rs_1"))
                .thenThrow(new ApiException(ErrorCode.NOT_FOUND, "예약을 찾을 수 없습니다"));

        ActionOutcome outcome = handler.complete(request(Map.of("reservation", "rs_1")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
    }

    private static ActionRequest request(Map<String, Object> fields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), fields, Map.of());
    }
}

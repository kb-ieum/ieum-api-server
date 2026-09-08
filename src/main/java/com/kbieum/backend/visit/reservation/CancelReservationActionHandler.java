package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.TaskProgressPort;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * FR-S-FIN-13(대면 업무 예약 취소). 필드 {@code reservation}(예약 id), 게이트 없음.
 *
 * <p>기존 {@code ReservationController#cancelReservation}(REST {@code DELETE /reservations/{id}})은
 * 예약을 만든 원 업무 인스턴스에 이어붙어 {@code TurnResumePort}로 그 세션에 알리는 용도라
 * (예약 직후 "취소" 버튼 같은 즉시 취소 시나리오), 나중에 별도 업무로 "예약 취소해줘"라고
 * 말하는 이 진입 action에는 맞지 않는다. 이 핸들러는 원 업무와 무관하게 소유자만 확인하고
 * 직접 취소한 뒤, 보통의 action 응답 경로로 결과를 돌려준다.
 */
@Component
@RequiredArgsConstructor
public class CancelReservationActionHandler implements ActionHandler {

    private final ReservationCommandRepository repository;
    private final TaskProgressPort taskProgressPort;

    @Override
    public ActionId supports() {
        return ActionId.FIN_13_CANCEL_RESERVATION;
    }

    @Override
    @Transactional
    public ActionOutcome complete(ActionRequest request) {
        String reservationId = text(request.fields().get("reservation"));
        if (reservationId == null) {
            return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT,
                    "취소하실 예약을 골라 주세요.", null, List.of("reservation"));
        }

        String status;
        try {
            status = repository.lockStatus(request.userId(), reservationId);
        } catch (ApiException exception) {
            return failed("그 예약을 찾을 수 없어요. 다시 확인해 주시겠어요?");
        }
        if ("completed".equals(status)) {
            return failed("이미 다녀오신 예약이라 취소할 수 없어요.");
        }
        if (!"cancelled".equals(status)) {
            repository.restoreAvailability(reservationId);
            repository.markCancelled(reservationId);
        }

        taskProgressPort.completeStep(request.progressId());
        return new ActionOutcome(ActionOutcome.Status.COMPLETED, "네, 예약을 취소했어요.", null, List.of());
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }

    private static String text(Object value) {
        return value instanceof String text && !text.isBlank() ? text.trim() : null;
    }
}

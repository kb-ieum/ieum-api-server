package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.StateId;
import java.util.List;
import java.util.Map;

/** FIN-08~10 완전대면 상담의 거주지 기준 예약 초안 생성 핸들러. */
public final class ConsultationReservationActionHandler implements ActionHandler {

    private final ActionId actionId;
    private final HomeLocationPort homeLocationPort;
    private final ReservationDraftPort reservationDraftPort;

    public ConsultationReservationActionHandler(
            ActionId actionId,
            HomeLocationPort homeLocationPort,
            ReservationDraftPort reservationDraftPort
    ) {
        this.actionId = actionId;
        this.homeLocationPort = homeLocationPort;
        this.reservationDraftPort = reservationDraftPort;
    }

    @Override
    public ActionId supports() {
        return actionId;
    }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        HomeLocationPort.HomeLocation home = homeLocationPort.findHome(request.userId()).orElse(null);
        if (home == null) {
            return failed("등록된 집 주소가 없어서 가까운 지점을 찾기 어려워요. 주소부터 등록해 주시겠어요?");
        }

        ReservationDraftPort.DraftView draft = reservationDraftPort.createFromHome(
                request.sessionId(), request.taskInstanceId(), request.progressId(),
                home.lat(), home.lng()).orElse(null);
        if (draft == null) {
            return failed("지금은 예약 가능한 지점을 찾지 못했어요. 잠시 후 다시 해볼까요?");
        }

        Map<String, Object> data = Map.of("draft", Map.of(
                "org_id", draft.orgId(),
                "slot_id", draft.slotId(),
                "visit_datetime", draft.visitDatetime().toString(),
                "source", draft.source(),
                "time_estimated", draft.timeEstimated()));
        return new ActionOutcome(
                ActionOutcome.Status.COMPLETED,
                "상담은 지점에서 도와드려요. 가까운 지점이랑 시간을 찾아드렸어요.",
                NextDirective.ofState(StateId.RESERVATION_DRAFT_READY, data),
                List.of());
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }
}

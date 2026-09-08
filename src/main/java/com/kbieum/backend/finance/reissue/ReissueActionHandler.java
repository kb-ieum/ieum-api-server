package com.kbieum.backend.finance.reissue;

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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * FR-S-FIN-07(통장 재발급) 진입 action. {@code feasible='N'}·완전대면 고정이라
 * 클라이언트에 내려보내지 않는다(docs/backend/10-channel-visit-rules.md 1-7절) — 진입
 * action이 디스패치되는 즉시 이 핸들러가 실행되어, 필드 입력도 게이트도 없이 곧바로
 * 집 좌표 기준 가장 가까운 지점의 예약 초안을 만들고 {@code RESERVATION_DRAFT_READY}를
 * 돌려준다. 단계 완료({@code completeStep})는 여기서 하지 않는다 — 실제 완료는 사용자가
 * 예약을 확정하는 시점({@code POST /reservations} → {@code ReservationService.confirm})이다.
 */
@Component
@RequiredArgsConstructor
public class ReissueActionHandler implements ActionHandler {

    private final HomeLocationPort homeLocationPort;
    private final ReservationDraftPort reservationDraftPort;

    @Override
    public ActionId supports() {
        return ActionId.FIN_07_REISSUE_APPLY;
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
        return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                "통장 재발급은 지점에서 도와드려야 해요. 가까운 지점이랑 시간을 찾아드렸어요.",
                NextDirective.ofState(StateId.RESERVATION_DRAFT_READY, data), List.of());
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }
}

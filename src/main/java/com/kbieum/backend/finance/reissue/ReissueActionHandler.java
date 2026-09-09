package com.kbieum.backend.finance.reissue;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.visit.api.ReservationDraftResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 *
 * <p>★ {@code data.draft}는 {@code GET /reservations/draft}와 <b>같은 스키마</b>여야 한다
 * (`ieum-spec/shared/05-next-data-schemas.md` 2-5절) — 그래서 {@link ReservationDraftResponse}의
 * 표시용 포맷터(날짜·거리·준비물)를 그대로 재사용한다. 예전엔 {@code org_id}·{@code slot_id}
 * 등 5개 필드만 보내서, 프론트의 {@code ReservationDraft.fromJson}이 {@code task_instance_id}
 * 등 없는 필드를 캐스팅하다 죽었다(2026-09-09).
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

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("draft", draftMap(draft));
        data.put("display", displayRows(draft));
        // ★ "있을 때만" — 최적화 제안·추정 안내가 없으면 문구를 지어내지 않는다
        //   (05-next-data-schemas.md 2-5절). FIN-07은 auto_nearest 고정이라 지금은 항상
        //   비지만, VISIT-03이 나중에 이 진입점에도 붙을 수 있어 조건은 남겨둔다.
        if (draft.optimizationReason() != null) {
            data.put("reason_display", draft.optimizationReason());
        }
        if (draft.timeEstimated()) {
            data.put("time_estimated_notice",
                    "정확한 방문 시간은 몰라서 좀 늦게 잡아뒀어요. 시간 바꾸셔도 돼요.");
        }
        data.put("actions", List.of(
                Map.of("id", "confirm", "label", "이대로 예약 신청"),
                Map.of("id", "change_org", "label", "다른 지점으로"),
                Map.of("id", "change_slot", "label", "다른 시간으로")));

        return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                "통장 재발급은 지점에서 도와드려야 해요. 가까운 지점이랑 시간을 찾아드렸어요.",
                NextDirective.ofState(StateId.RESERVATION_DRAFT_READY, data), List.of());
    }

    /** {@code GET /reservations/draft}(`ReservationDraftResponse.Draft.from`)와 같은 필드 그대로. */
    private static Map<String, Object> draftMap(ReservationDraftPort.DraftView draft) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("task_instance_id", draft.taskInstanceId());
        map.put("step_progress_id", draft.stepProgressId());
        map.put("business_type", draft.businessType());
        map.put("org", orgMap(draft));
        map.put("slot_id", draft.slotId());
        map.put("visit_datetime", draft.visitDatetime().toString());
        map.put("visit_datetime_display", ReservationDraftResponse.dateTimeDisplay(draft.visitDatetime()));
        map.put("source", draft.source());
        map.put("optimization_reason", draft.optimizationReason());
        map.put("time_estimated", draft.timeEstimated());
        map.put("preparation", ReservationDraftResponse.preparations(draft.businessType()));
        map.put("expected_duration_min", draft.expectedDurationMin());
        map.put("receipt_number", draft.receiptNumber());
        return map;
    }

    private static Map<String, Object> orgMap(ReservationDraftPort.DraftView draft) {
        Map<String, Object> org = new LinkedHashMap<>();
        org.put("org_id", draft.orgId());
        org.put("name", draft.orgName());
        org.put("address", draft.orgAddress());
        org.put("lat", draft.orgLat());
        org.put("lng", draft.orgLng());
        org.put("distance_m", draft.distanceM());
        org.put("distance_display", ReservationDraftResponse.walkingDisplay(draft.distanceM()));
        return org;
    }

    /** 어디서 → 언제 → 준비물 → 걸리는 시간. ★ 순서가 계약이다(2-5절). */
    private static List<Map<String, String>> displayRows(ReservationDraftPort.DraftView draft) {
        List<Map<String, String>> rows = new ArrayList<>();
        String distanceDisplay = ReservationDraftResponse.walkingDisplay(draft.distanceM());
        rows.add(Map.of("label", "어디서", "value", draft.orgName() + " (" + distanceDisplay + ")"));
        rows.add(Map.of("label", "언제",
                "value", ReservationDraftResponse.dateTimeDisplay(draft.visitDatetime())));
        List<String> preparation = ReservationDraftResponse.preparations(draft.businessType());
        if (!preparation.isEmpty()) {
            rows.add(Map.of("label", "준비물", "value", String.join(", ", preparation)));
        }
        rows.add(Map.of("label", "걸리는 시간", "value", draft.expectedDurationMin() + "분"));
        return rows;
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }
}

package com.kbieum.backend.visit.api;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.visit.organization.BranchSearchContextStore;
import com.kbieum.backend.visit.reservation.ReservationDraftService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PlaceSearchActionHandler implements ActionHandler {

    private static final String FIELD = "selected_org_id";

    private final BranchSearchContextStore searchContextStore;
    private final ReservationDraftService draftService;

    @Override
    public ActionId supports() {
        return ActionId.PLACE_SEARCH;
    }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        Map<String, Object> fields = request.fields() == null ? Map.of() : request.fields();
        Object rawOrgId = fields.get(FIELD);
        if (!(rawOrgId instanceof String orgId) || orgId.isBlank()) {
            return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT,
                    "지점을 선택해 주세요.", null, List.of(FIELD));
        }
        if (request.taskInstanceId() == null || request.progressId() == null) {
            return failed("예약할 방문 업무를 찾지 못했어요. 다시 시도해 주세요.");
        }

        var searchContext = searchContextStore.find(request.userId()).orElse(null);
        if (searchContext == null || !searchContext.contains(orgId.trim())) {
            return failed("지점 목록을 다시 확인한 뒤 선택해 주세요.");
        }

        try {
            draftService.selectOrganization(
                    request.userId(), request.sessionId(), request.taskInstanceId(), request.progressId(),
                    orgId.trim(), searchContext.originLat(), searchContext.originLng());
            return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                    "선택하신 지점의 가장 빠른 예약 시간을 찾아뒀어요.", null, List.of());
        } catch (ApiException exception) {
            if (exception.code() == ErrorCode.SLOT_UNAVAILABLE) {
                return failed("선택한 지점에는 예약 가능한 시간이 없어요. 다른 지점을 선택해 주세요.");
            }
            if (exception.code() == ErrorCode.NOT_FOUND) {
                return failed("선택한 지점이나 방문 업무를 찾지 못했어요. 다시 확인해 주세요.");
            }
            throw exception;
        }
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }
}

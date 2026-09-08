package com.kbieum.backend.finance.account;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.error.ApiException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin12MainAccountActionHandler implements ActionHandler {
    private final RepresentativeAccountService service;
    private final TaskProgressPort taskProgressPort;

    @Override
    public ActionId supports() { return ActionId.FIN_12_MAIN_ACCOUNT; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        String accountId = request.fields().get("account") instanceof String value && !value.isBlank()
                ? value.trim() : null;
        if (accountId == null) {
            return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT,
                    "대표 계좌를 선택해 주세요.", null, List.of("account"));
        }
        try {
            service.change(request.userId(), accountId);
        } catch (ApiException exception) {
            return new ActionOutcome(ActionOutcome.Status.FAILED,
                    "선택한 계좌를 찾을 수 없어요. 다시 골라 주세요.", null, List.of());
        }
        taskProgressPort.completeStep(request.progressId());
        return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                "대표 계좌로 변경했어요.", null, List.of());
    }
}

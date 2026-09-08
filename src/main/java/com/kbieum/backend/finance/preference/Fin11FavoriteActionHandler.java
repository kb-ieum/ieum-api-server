package com.kbieum.backend.finance.preference;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin11FavoriteActionHandler implements ActionHandler {
    private final FavoriteService service;
    private final TaskProgressPort taskProgressPort;

    @Override
    public ActionId supports() { return ActionId.FIN_11_FAVORITE; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        String alias = text(request.fields().get("alias"));
        String accountNumber = text(request.fields().get("account_number"));
        List<String> missing = new ArrayList<>();
        if (alias == null) missing.add("alias");
        if (accountNumber == null) missing.add("account_number");
        if (!missing.isEmpty()) {
            return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT,
                    "즐겨찾기 정보를 확인해 주세요.", null, missing);
        }
        try {
            service.create(request.userId(), new FavoriteRequest(alias, null, accountNumber));
        } catch (ApiException exception) {
            String message = exception.code() == ErrorCode.FAVORITE_ALIAS_DUPLICATE
                    ? "이미 사용 중인 별칭이에요. 다른 이름으로 등록해 주세요."
                    : "그 계좌를 찾을 수 없어요. 번호를 다시 확인해 주시겠어요?";
            return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
        }
        taskProgressPort.completeStep(request.progressId());
        return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                alias + "으로 즐겨찾기에 등록했어요.", null, List.of());
    }

    private static String text(Object value) {
        return value instanceof String text && !text.isBlank() ? text.trim() : null;
    }
}

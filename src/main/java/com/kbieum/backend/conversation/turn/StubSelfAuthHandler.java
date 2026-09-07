package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * ★ 임시 스텁 — auth(레인 C)가 진짜 {@code SELF_AUTH} 핸들러(PIN BCrypt 검증)를 구현하면
 * 이 클래스는 지운다(빈 충돌).
 *
 * <p>이슈 #6의 완료 조건은 "SELF_AUTH 등 ActionHandler 스텁으로 전체 왕복이 동작"하는
 * 것을 증명하는 것이지 실제 인증이 아니다. 고정값과 비교해 성공/실패(동기 4xx) 두 경로를
 * 전부 보여준다 — {@code failure_mode='sync_4xx'}이므로 실패는 예외를 던진다
 * (docs/backend/02-contract.md 3절).
 */
@Component
public class StubSelfAuthHandler implements ActionHandler {

    private static final String STUB_PIN = "0000";

    @Override
    public ActionId supports() {
        return ActionId.SELF_AUTH;
    }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        Object secret = request.transientFields().get("secret");
        if (!STUB_PIN.equals(secret)) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다");
        }
        return new ActionOutcome(ActionOutcome.Status.COMPLETED, "확인됐어요.", null, List.of());
    }
}

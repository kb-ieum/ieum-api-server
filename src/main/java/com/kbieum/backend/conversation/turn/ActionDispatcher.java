package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 허브의 action 디스패치 지점 — docs/backend/02-contract.md 3-1절 그대로 이게 전부다.
 *
 * <p>Spring이 주입해주는 {@code List<ActionHandler>}를 {@link ActionHandler#supports()}
 * 기준 맵으로 만든다. ★ action을 추가할 때 이 클래스를 고치지 않는다 — 새 핸들러가
 * {@code @Component}로 등록되면 자동으로 여기 들어온다(이슈 #6 완료 조건 5).
 */
@Slf4j
@Component
public class ActionDispatcher {

    private final Map<ActionId, ActionHandler> handlers;

    public ActionDispatcher(List<ActionHandler> handlers) {
        this.handlers = handlers.stream()
                .collect(Collectors.toUnmodifiableMap(ActionHandler::supports, Function.identity()));
        log.debug("action 핸들러 등록: {}", this.handlers.keySet());
    }

    /**
     * @throws ApiException {@code NOT_FOUND} — 등록된 핸들러가 없는 action.
     *         {@code failure_mode='sync_4xx'}인 action의 실패는 핸들러 자신이 던진
     *         {@link ApiException}이 그대로 여기를 통과해 호출자에게 전파된다.
     */
    public ActionOutcome dispatch(ActionId actionId, ActionRequest request) {
        ActionHandler handler = handlers.get(actionId);
        if (handler == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "등록된 핸들러가 없는 action: " + actionId.value());
        }
        return handler.complete(request);
    }
}

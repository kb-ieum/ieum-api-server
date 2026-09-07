package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TurnResumePort;
import com.kbieum.backend.contract.value.ActionProgressId;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * {@code POST /actions/{action_progress_id}/complete} — docs/04-endpoints.md 3-B절.
 *
 * <p>★ 엔드포인트는 {@code conversation/turn}(레인 A)이 소유하고, 검증은 {@code action_id}로
 * {@link ActionDispatcher}에 위임한다(docs/backend/01-architecture.md 5-1절). 이 이슈에서는
 * {@code GET /actions/{id}} · {@code PATCH .../fields}는 범위 밖이다 — 완료 조건이 요구하는
 * 것은 "스텁 핸들러로 전체 왕복이 동작"이고, 그 왕복의 핵심 지점은 {@code /complete}다.
 */
@RestController
@RequestMapping("/api/v1/actions")
@RequiredArgsConstructor
public class ActionController {

    private final ActionProgressStore actionProgressStore;
    private final ActionDispatcher actionDispatcher;
    private final TurnResumePort turnResumePort;

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    @PostMapping("/{actionProgressId}/complete")
    public ResponseEntity<ActionAcceptedResponse> complete(
            @PathVariable String actionProgressId,
            @RequestBody(required = false) Map<String, Object> transientFields
    ) {
        ActionProgressId id = new ActionProgressId(actionProgressId);
        ActionProgressStore.Entry entry = actionProgressStore.find(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "action_progress를 찾을 수 없음: " + actionProgressId));

        ActionRequest request = new ActionRequest(
                entry.userId(), entry.sessionId(), id, entry.fields(),
                transientFields == null ? Map.of() : transientFields
        );

        ActionOutcome outcome = actionDispatcher.dispatch(entry.actionId(), request);

        if (outcome.status() == ActionOutcome.Status.AWAITING_INPUT) {
            throw new ApiException(ErrorCode.FIELDS_INCOMPLETE, "필수 필드가 덜 찼습니다", outcome.missingFields());
        }

        String requestId = turnResumePort.resume(entry.sessionId(), id, outcome);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new ActionAcceptedResponse(requestId, pollAfterMs));
    }

    /**
     * ★ 임시 — {@code common/}의 전역 {@code @RestControllerAdvice}가 아직 없다
     * (소유자 미지정, docs/backend/01-architecture.md 6절). 이 컨트롤러의 왕복이 실제로
     * 동기 4xx/에러 형태로 응답하는 것까지 보여야 완료 조건 3이 증명되므로, 우선 이
     * 컨트롤러에 국한해 최소한으로 맞춘다. {@code common/} 소유자가 정해지면 전역
     * advice로 옮기고 이 메서드는 지운다.
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        Map<String, Object> body = Map.of("error", Map.of(
                "code", ex.code().name(),
                "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail()
        ));
        return ResponseEntity.status(ex.code().httpStatus()).body(body);
    }
}

package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.envelope.FieldView;
import com.kbieum.backend.contract.envelope.TurnContext;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TurnResumePort;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.tts.TtsService;
import com.kbieum.backend.nlu.catalog.ActionCatalogRepository;
import com.kbieum.backend.nlu.catalog.ActionFieldSpec;
import com.kbieum.backend.nlu.catalog.ActionMasterView;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * {@code /actions/*} 계열 — ieum-spec/shared/04-endpoints.md 3-1절·3-B절.
 *
 * <p>★ 엔드포인트는 {@code conversation/turn}(레인 A)이 소유하고, 검증은 {@code action_id}로
 * {@link ActionDispatcher}에 위임한다(docs/backend/01-architecture.md 5-1절).
 *
 * <p>이슈 #6은 {@code POST .../complete}만 다뤘고, 이슈 #30이 {@code GET}·
 * {@code PATCH .../fields}·{@code POST .../help}를 마저 채웠다. 필드 값·라벨은 여전히
 * {@link ActionProgressStore}(인메모리 스텁)와 {@code ACTION_MASTER.field_schema}에서
 * 나온다 — 진짜 {@code ACTION_PROGRESS} 영속이 붙기 전까지의 잠정 구현이다.
 */
@RestController
@RequestMapping("/api/v1/actions")
@RequiredArgsConstructor
public class ActionController {
    private static final String COMPLETED_GATE = "_completed_gate";

    private final ActionProgressStore actionProgressStore;
    private final ActionDispatcher actionDispatcher;
    private final TurnResumePort turnResumePort;
    private final ActionCatalogRepository catalogRepository;
    private final SessionStore sessionStore;
    private final ConversationMessageService conversationMessageService;
    private final TtsService ttsService;
    private final TurnResultRegistry turnResultRegistry;
    private final Clock clock;
    private final AccountAccessAuthPort accessAuthPort;

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    @PostMapping("/{actionProgressId}/complete")
    public ResponseEntity<ActionAcceptedResponse> complete(
            @PathVariable String actionProgressId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) Map<String, Object> transientFields
    ) {
        ActionProgressId id = new ActionProgressId(actionProgressId);
        ActionProgressStore.Entry entry = findEntry(id);
        String userId = accessAuthPort.authenticate(bearerToken(authorization), deviceId);
        if (!entry.userId().equals(userId) || !entry.deviceId().equals(deviceId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "action_progress를 찾을 수 없음: " + id.value());
        }
        if (entry.completed().get()) {
            throw new ApiException(ErrorCode.ACTION_ALREADY_COMPLETED,
                    "이미 완료된 action입니다: " + actionProgressId);
        }

        ActionRequest request = new ActionRequest(
                entry.userId(), entry.deviceId(), entry.sessionId(), id,
                entry.taskInstanceId(), entry.progressId(), entry.fields(),
                transientFields == null ? Map.of() : transientFields
        );

        ActionOutcome outcome = actionDispatcher.dispatch(entry.actionId(), request);

        ActionProgressId responseProgressId = id;
        if (outcome.status() == ActionOutcome.Status.AWAITING_GATE && outcome.next() != null) {
            ActionId gate = ActionId.valueOf(outcome.next().id());
            responseProgressId = actionProgressStore.create(entry.userId(), entry.deviceId(), entry.sessionId(),
                    gate, Map.of(), entry.taskInstanceId(), entry.progressId(), id);
        } else if (outcome.status() == ActionOutcome.Status.COMPLETED
                && entry.parentActionProgressId() != null) {
            actionProgressStore.markCompleted(id);
            ActionProgressStore.Entry parent = findEntry(entry.parentActionProgressId());
            ActionRequest resumed = new ActionRequest(parent.userId(), parent.deviceId(), parent.sessionId(),
                    entry.parentActionProgressId(), parent.taskInstanceId(), parent.progressId(), parent.fields(),
                    Map.of(COMPLETED_GATE, entry.actionId().value()));
            outcome = actionDispatcher.dispatch(parent.actionId(), resumed);
            responseProgressId = entry.parentActionProgressId();
        }

       if (outcome.status() == ActionOutcome.Status.AWAITING_INPUT) {
           throw new ApiException(ErrorCode.FIELDS_INCOMPLETE, "필수 필드가 덜 찼습니다", outcome.missingFields());
       }
       if (outcome.status() == ActionOutcome.Status.COMPLETED) {
           actionProgressStore.markCompleted(responseProgressId); // ★ 재제출 시 409 판정
       }
        if (outcome.status() == ActionOutcome.Status.COMPLETED && outcome.next() == null) {
            // ★ ConversationService.dispatchAction과 동일한 정리 — 이 경로(게이트 완료 후
            //   비동기 재개)는 그 메서드를 거치지 않아서, 여기서 안 비우면 세션의
            //   in-progress 업무가 완료된 뒤에도 계속 남아 이후 턴마다 채널 평가가
            //   이미 끝난 업무를 대상으로 실행돼 오류가 난다.
            sessionStore.find(entry.sessionId()).ifPresent(s -> s.setInProgressQueueItemId(null));
        }

       String requestId = turnResumePort.resume(entry.sessionId(), responseProgressId, outcome);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new ActionAcceptedResponse(requestId, pollAfterMs));
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }

    /** 현재 action 상태 조회 — 앱 재시작·화면 재진입 시 프리필 복원용. */
    @GetMapping("/{actionProgressId}")
    public ActionView get(@PathVariable String actionProgressId) {
        ActionProgressId id = new ActionProgressId(actionProgressId);
        ActionProgressStore.Entry entry = findEntry(id);
        ActionMasterView master = findMaster(entry);

        List<FieldView> fields = toFieldViews(master.fields(), entry);
        String status = entry.completed().get() ? "completed" : "pending";
        // ★ submit_label은 ACTION_MASTER에 저장된 값이 없다(컬럼 자체가 없음) — action마다 다른
        //   문구(예: "이대로 보내기")를 지어내지 않고 모든 action에 같은 일반 문구를 쓴다.
        return new ActionView(id.value(), entry.actionId().value(), master.label(), status, fields, "이대로 진행하기");
    }

    /** 필드 부분 갱신 — 보낸 키만 바뀐다. */
    @PatchMapping("/{actionProgressId}/fields")
    public FieldsPatchResponse patchFields(@PathVariable String actionProgressId, @RequestBody Map<String, Object> updates) {
        ActionProgressId id = new ActionProgressId(actionProgressId);
        ActionProgressStore.Entry entry = findEntry(id);
        if (entry.completed().get()) {
            throw new ApiException(ErrorCode.ACTION_ALREADY_COMPLETED, "이미 완료된 action입니다: " + actionProgressId);
        }
        ActionMasterView master = findMaster(entry);
        Map<String, ActionFieldSpec> specByKey = master.fields().stream()
                .collect(Collectors.toMap(ActionFieldSpec::key, spec -> spec));

        for (Map.Entry<String, Object> update : updates.entrySet()) {
            ActionFieldSpec spec = specByKey.get(update.getKey());
            if (spec == null) {
                continue; // ★ 스키마에 없는 키는 조용히 무시한다 — 저장하지 않는다
            }
            FieldValidation.validate(spec.type(), update.getValue());
        }

        actionProgressStore.updateFields(id, updates);
        ActionProgressStore.Entry updated = findEntry(id);

        List<FieldView> fields = toFieldViews(master.fields(), updated);
        boolean allRequiredFilled = master.fields().stream()
                .filter(ActionFieldSpec::required)
                .allMatch(spec -> updated.fields().get(spec.key()) != null);
        return new FieldsPatchResponse(fields, allRequiredFilled);
    }

    /** 도움 요청("잘 모르겠어요" 버튼) — LLM을 태우지 않는다. ieum-spec/shared/04-endpoints.md 3-B절. */
    @PostMapping("/{actionProgressId}/help")
    public ResponseEntity<ActionAcceptedResponse> help(@PathVariable String actionProgressId) {
        ActionProgressId id = new ActionProgressId(actionProgressId);
        ActionProgressStore.Entry entry = findEntry(id);
        Session session = sessionStore.find(entry.sessionId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "세션을 찾을 수 없음: " + entry.sessionId()));
        session.setRealtimeSignals(session.getRealtimeSignals().incrementHelp());

        // ★ 문서 3-B절 예시는 "보낼 금액만 알려주시면 돼요"처럼 다음 미완료 필드를 구체적으로
        //   짚어주지만, 그러려면 그 필드의 사람이 읽는 라벨을 골라야 해서 지금 가진 재료로는
        //   과하게 구체적인 문구를 지어내는 셈이 된다. 안전한 일반 안내 문구로 채운다.
        String message = "천천히 하셔도 괜찮아요. 하시던 대로 이어서 해주시면 돼요.";
        conversationMessageService.recordHelpRequest(entry.sessionId(), session.getTurnSeq(), message, clock.instant());

        Optional<String> audioUrl = ttsService.synthesizeToUrl(message);
        String requestId = "rq_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        turnResultRegistry.put(requestId, new Envelope(message, audioUrl.orElse(null), null, new TurnContext(id)));

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new ActionAcceptedResponse(requestId, pollAfterMs));
    }

    private ActionProgressStore.Entry findEntry(ActionProgressId id) {
        return actionProgressStore.find(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "action_progress를 찾을 수 없음: " + id.value()));
    }

    private ActionMasterView findMaster(ActionProgressStore.Entry entry) {
        return catalogRepository.findActionMaster(entry.actionId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "action_master를 찾을 수 없음: " + entry.actionId().value()));
    }

    private static List<FieldView> toFieldViews(List<ActionFieldSpec> specs, ActionProgressStore.Entry entry) {
        return specs.stream()
                .map(spec -> {
                    Object value = entry.fields().get(spec.key());
                    String display = FieldValidation.display(spec.type(), value);
                    String filledVia = entry.filledVia().get(spec.key());
                    return new FieldView(spec.key(), spec.label(), spec.type(), value, display, null, spec.required(), filledVia);
                })
                .toList();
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

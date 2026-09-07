package com.kbieum.backend.conversation.api;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.envelope.TurnContext;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.message.MessageStatus;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.session.TaskQueueItem;
import com.kbieum.backend.conversation.turn.ActionDispatcher;
import com.kbieum.backend.conversation.turn.ResponseAssembler;
import com.kbieum.backend.conversation.turn.ResponseTemplates;
import com.kbieum.backend.conversation.turn.TaskQueueOrchestrator;
import com.kbieum.backend.conversation.turn.TurnResultRegistry;
import com.kbieum.backend.conversation.tts.TtsService;
import com.kbieum.backend.nlu.catalog.ActionCatalogEntry;
import com.kbieum.backend.nlu.catalog.ActionCatalogRepository;
import com.kbieum.backend.nlu.llm.TurnParseRequest;
import com.kbieum.backend.nlu.llm.TurnParseResult;
import com.kbieum.backend.nlu.llm.TurnParser;
import com.kbieum.backend.nlu.postprocess.PostprocessResult;
import com.kbieum.backend.nlu.postprocess.SttPostprocessor;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * 실제 대화 파이프라인 배선 — docs/backend/04-conversation-pipeline.md 1절.
 * 이슈 #28(대화 파이프라인 배선)이 {@code ConversationMockService}(이슈 #1의 고정 응답
 * 목)를 대체한다. 이슈 #37이 이슈 #3에서 만들어둔 {@code conversation/message} 부품
 * (세션·메시지 영속, 이력 조회)을 이 배선에 마저 연결했다.
 *
 * <p>흐름: 후처리({@code nlu/postprocess}) → LLM 턴 파싱({@code nlu/llm}) → 큐 판단·승격
 * ({@code conversation/turn.TaskQueueOrchestrator}) → 진입 action 디스패치
 * ({@code conversation/turn.ActionDispatcher}) → 응답 조립({@code conversation/turn.ResponseAssembler})
 * → TTS({@code conversation/tts}) → 대화 이력 영속({@code conversation/message}).
 *
 * <p>★ 이번 이슈에서 뺀 것 — 사용자와 합의:
 * <ul>
 *   <li><b>CHN-01/02/03 채널판정</b>(문서 1절 ③) — 대면 전환을 언제 제안할지 정하는
 *       스코어링 로직 자체가 아직 없다. 별도 이슈로 미룬다.</li>
 *   <li><b>잡담 응답 생성</b> — 문서 8절에 "🔲 잡담 응답의 길이 상한"으로 명시된 대로
 *       잡담 답변 자체가 아직 미정이다. 업무 후보가 없는 정상 발화는 임시로
 *       {@link ResponseTemplates#GREETING}만 돌려준다(지어낸 문구를 새로 만들지 않기 위함).</li>
 *   <li><b>OUT_OF_SCOPE 안내 대상</b>({@link ResponseTemplates#outOfScope(String)}의
 *       {@code referral})도 어디로 안내할지 정해진 값이 없어 같은 임시 경로를 탄다.</li>
 *   <li><b>진행중 업무의 {@code action_progress_id} 재조회</b> — 이번 턴에 직접 승격·디스패치한
 *       action의 진행 상황만 {@code context}에 실린다. 이전 턴에 이미 진행중이던 업무를 이어갈
 *       때 그 {@code action_progress_id}를 다시 찾아오는 배선은 아직 없다({@link TaskQueueItem}에
 *       그 값을 보관하지 않는다 — docs/backend/03-database.md 7절 스키마를 건드리는 일이라 이
 *       이슈에서는 하지 않았다).</li>
 *   <li><b>턴 처리 실패 시 assistant 메시지 row 영속</b> — {@code buildEnvelope}이 예외를
 *       던지면(파싱 이후 알 수 없는 오류) {@link ResponseTemplates#EXECUTION_ERROR}로 안전하게
 *       응답은 하지만, 그 응답을 이력에 남기지는 않는다. 문서 1절 다이어그램의
 *       "assistant 메시지 row 생성(status=processing) → ... → status=ready" 2단계 갱신
 *       흐름 자체가 아직 없고(지금은 결과가 확정된 뒤 한 번에 row를 만든다), 그 배선까지 하려면
 *       {@code ConversationMessageService}에 상태 갱신 메서드가 새로 필요해 범위를 넘는다.</li>
 * </ul>
 * 반대로 실제로 동작하는 것: LLM 파싱, 카탈로그 기반 큐잉·승격, action 디스패치(현재
 * 등록된 핸들러는 {@code StubSelfAuthHandler}뿐이라 다른 업무는 {@code NOT_FOUND}로 실패하는데,
 * 그 실패도 문서 7절의 "업무 실행 중 백엔드 오류" 폴백으로 안전하게 처리된다), 공감+템플릿
 * 조립, TTS, 그리고 세션·발화·응답의 {@code CONVERSATION_SESSION}/{@code CONVERSATION_MESSAGE}
 * 영속과 다음 턴을 위한 최근 대화 이력 조회.
 */
@Slf4j
@Service
public class ConversationService {

    private final SessionStore sessionStore;
    private final SttPostprocessor sttPostprocessor;
    private final TurnParser turnParser;
    private final ActionCatalogRepository catalogRepository;
    private final TaskQueueOrchestrator taskQueueOrchestrator;
    private final ActionDispatcher actionDispatcher;
    private final TtsService ttsService;
    private final TurnResultRegistry turnResultRegistry;
    private final ConversationMessageService conversationMessageService;
    private final Clock clock;

    private final Map<String, String> sessionIdByDevice = new ConcurrentHashMap<>();
    private final Map<String, Session> pendingTurns = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    /** 이슈 #37 — LLM 파싱에 넘기는 최근 대화는 최대 3턴(docs/backend/04-conversation-pipeline.md 3-2절). */
    private static final int RECENT_TURNS_LIMIT = 3;

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    public ConversationService(SessionStore sessionStore, SttPostprocessor sttPostprocessor, TurnParser turnParser,
                                ActionCatalogRepository catalogRepository, TaskQueueOrchestrator taskQueueOrchestrator,
                                ActionDispatcher actionDispatcher, TtsService ttsService,
                                TurnResultRegistry turnResultRegistry, ConversationMessageService conversationMessageService,
                                Clock clock) {
        this.sessionStore = sessionStore;
        this.sttPostprocessor = sttPostprocessor;
        this.turnParser = turnParser;
        this.catalogRepository = catalogRepository;
        this.taskQueueOrchestrator = taskQueueOrchestrator;
        this.actionDispatcher = actionDispatcher;
        this.ttsService = ttsService;
        this.turnResultRegistry = turnResultRegistry;
        this.conversationMessageService = conversationMessageService;
        this.clock = clock;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    public MessageAcceptedResponse accept(String deviceId, MessageRequest request) {
        Session session = resolveSession(deviceId);
        session.nextTurnSeq(); // ★ POST /actions/{id}/help(이슈 #30)가 "직전 턴" 번호로 쓴다
        String requestId = newId("rq");
        pendingTurns.put(requestId, session);
        log.debug("발화 접수: device={} session={} requestId={}", deviceId, session.getSessionId(), requestId);
        executor.execute(() -> processTurn(session, requestId, request.text()));
        return new MessageAcceptedResponse(session.getSessionId(), requestId, pollAfterMs);
    }

    /** {@code POST /conversations/{session_id}/end} — 인메모리 세션 폐기 + 영속 이력에 종료 기록. */
    public void endSession(String sessionId) {
        sessionStore.end(sessionId);
        conversationMessageService.endSession(sessionId, clock.instant());
    }

    public TurnPollResponse poll(String requestId) {
        var resolved = turnResultRegistry.find(requestId);
        if (resolved.isPresent()) {
            return TurnPollResponse.ready(resolved.get());
        }
        if (pendingTurns.containsKey(requestId)) {
            return TurnPollResponse.processing();
        }
        return TurnPollResponse.failed("요청을 찾을 수 없어요. 다시 말씀해 주시겠어요?");
    }

    /**
     * 기억해둔 세션이 아직 살아 있으면 그대로 쓰고, 없거나 유휴 TTL을 넘겼으면 새로 만든다.
     * 새로 만든 세션은 {@code CONVERSATION_SESSION}에도 영속 기록을 남긴다(이슈 #37).
     */
    private Session resolveSession(String deviceId) {
        String rememberedId = sessionIdByDevice.get(deviceId);
        if (rememberedId != null) {
            var existing = sessionStore.find(rememberedId);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Session session = sessionStore.create(deviceId);
        sessionIdByDevice.put(deviceId, session.getSessionId());
        conversationMessageService.startSession(session.getSessionId(), session.getUserId(), session.getStartedAt());
        return session;
    }

    private void processTurn(Session session, String requestId, String rawText) {
        try {
            Instant requestedAt = clock.instant();
            conversationMessageService.recordUserUtterance(
                    session.getSessionId(), session.getTurnSeq(), rawText, null, null, requestedAt);

            Envelope envelope = buildEnvelope(session, rawText);

            conversationMessageService.recordAssistantUtterance(session.getSessionId(), session.getTurnSeq(),
                    envelope.message(), MessageStatus.READY, null, requestedAt, clock.instant());
            turnResultRegistry.put(requestId, envelope);
        } catch (Exception e) {
            // ★ 문서 7절 "공통 원칙: 어떤 실패든 대화를 끊지 않는다" — 여기서 잡지 못한 예외까지
            //   전부 안전한 응답으로 바꾼다. (이 경로는 이력에 남기지 않는다 — 클래스 상단 참고)
            log.warn("턴 처리 중 예상치 못한 오류 — 대화는 계속한다: {}", e.toString());
            turnResultRegistry.put(requestId, Envelope.of(ResponseTemplates.EXECUTION_ERROR));
        } finally {
            pendingTurns.remove(requestId);
        }
    }

    /** package-private — 비동기 경유 없이 테스트가 한 턴의 결과를 바로 확인할 수 있게 한다. */
    Envelope buildEnvelope(Session session, String rawText) {
        PostprocessResult postprocess = sttPostprocessor.postprocess(rawText);
        TurnParseResult parsed = turnParser.parse(new TurnParseRequest(
                conversationMessageService.recentTurns(session.getSessionId(), RECENT_TURNS_LIMIT),
                null,      // ★ Session.lastSystemQuestion을 채우는 쪽이 아직 없어 항상 null이다
                inProgressTaskTypeId(session),
                inProgressFields(session),
                LocalDate.now(clock.withZone(ZoneOffset.ofHours(9))),
                postprocess.normalizedText(),
                postprocess.rawText()
        ));

        TurnOutcome outcome = switch (parsed.safetyCategory() == null
                ? TurnParseResult.SafetyCategory.NORMAL : parsed.safetyCategory()) {
            case CRISIS -> new TurnOutcome(ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.CRISIS), null, null);
            case OUT_OF_SCOPE -> chitchatPlaceholder(parsed); // ★ referral 대상 미정, 클래스 상단 참고
            case NORMAL -> parsed.taskCandidates().isEmpty()
                    ? chitchatPlaceholder(parsed)
                    : handleTaskCandidates(session, parsed);
        };

        Optional<String> audioUrl = ttsService.synthesizeToUrl(outcome.message());
        return new Envelope(outcome.message(), audioUrl.orElse(null), outcome.next(), outcome.context());
    }

    private TurnOutcome chitchatPlaceholder(TurnParseResult parsed) {
        return new TurnOutcome(ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.GREETING), null, null);
    }

    /** 새 후보를 큐에 넣고, 유휴 상태면 하나를 승격해 진입 action을 디스패치한다. */
    private TurnOutcome handleTaskCandidates(Session session, TurnParseResult parsed) {
        Map<String, ActionCatalogEntry> catalogByTaskType = catalogRepository.findEntryActionCatalog().stream()
                .collect(Collectors.toMap(ActionCatalogEntry::taskTypeId, e -> e));

        ActionCatalogEntry firstEnqueued = null;
        for (TurnParseResult.TaskCandidate candidate : parsed.taskCandidates()) {
            ActionCatalogEntry entry = candidate.taskTypeId() == null ? null : catalogByTaskType.get(candidate.taskTypeId());
            if (entry == null) {
                log.debug("카탈로그에 없는 taskTypeId — 건너뜀: {}", candidate.taskTypeId());
                continue;
            }
            taskQueueOrchestrator.enqueue(session, entry.taskTypeId(), ActionId.valueOf(entry.actionId()),
                    candidate.slots(), candidate.confidence(), candidate.mentionOrder(), clock.instant());
            if (firstEnqueued == null) {
                firstEnqueued = entry;
            }
        }

        if (firstEnqueued == null) {
            return chitchatPlaceholder(parsed); // ★ 후보는 있었지만 전부 카탈로그 매핑 실패
        }

        Optional<TaskQueueOrchestrator.Promotion> promotion = taskQueueOrchestrator.promoteNextIfIdle(session);
        if (promotion.isEmpty()) {
            // ★ 이미 진행중 업무가 있음 — 5-2절 "여러 업무" 문구로 큐에 넣었음을 알린다
            String message = ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.queueNextTask(firstEnqueued.label()));
            return new TurnOutcome(message, null, null);
        }

        return dispatchEntryAction(session, promotion.get(), parsed.empathyLine());
    }

    private TurnOutcome dispatchEntryAction(Session session, TaskQueueOrchestrator.Promotion promotion, String empathyLine) {
        try {
            ActionRequest request = new ActionRequest(session.getUserId(), session.getSessionId(),
                    promotion.actionProgressId(), promotion.queueItem().slots(), Map.of());
            ActionOutcome outcome = actionDispatcher.dispatch(promotion.actionId(), request);
            String message = ResponseAssembler.assemble(empathyLine, outcome.message());
            boolean noMoreProgress = outcome.status() == ActionOutcome.Status.COMPLETED && outcome.next() == null;
            TurnContext context = noMoreProgress ? null : new TurnContext(promotion.actionProgressId());
            return new TurnOutcome(message, outcome.next(), context);
        } catch (ApiException e) {
            // ★ 문서 7절 "업무 실행 중 백엔드 오류" 폴백. 지금은 StubSelfAuthHandler 외에 등록된
            //   핸들러가 없어 실제 업무 진입은 전부 이 경로를 탄다(NOT_FOUND) — 각 레인이 진짜
            //   핸들러를 등록하면 자연히 위 정상 경로로 바뀐다.
            log.warn("진입 action 디스패치 실패 — {}: {}", promotion.actionId(), e.getMessage());
            String message = ResponseAssembler.assemble(empathyLine, ResponseTemplates.EXECUTION_ERROR);
            return new TurnOutcome(message, null, new TurnContext(promotion.actionProgressId()));
        }
    }

    private String inProgressTaskTypeId(Session session) {
        return inProgressQueueItem(session).map(TaskQueueItem::taskTypeId).orElse(null);
    }

    private Map<String, Object> inProgressFields(Session session) {
        return inProgressQueueItem(session).map(TaskQueueItem::slots).orElse(Map.of());
    }

    private Optional<TaskQueueItem> inProgressQueueItem(Session session) {
        String id = session.getInProgressQueueItemId();
        if (id == null) {
            return Optional.empty();
        }
        return session.getTaskQueue().stream().filter(item -> item.queueItemId().equals(id)).findFirst();
    }

    private static String newId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private record TurnOutcome(String message, NextDirective next, TurnContext context) {
    }
}

package com.kbieum.backend.conversation.api;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.envelope.TurnContext;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.message.MessageStatus;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.session.TaskQueueItem;
import com.kbieum.backend.conversation.session.LastSystemQuestion;
import com.kbieum.backend.conversation.session.QuestionType;
import com.kbieum.backend.conversation.session.ExpectedAnswerShape;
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
 * (세션·메시지 영속, 이력 조회)을 이 배선에 마저 연결했고, 이슈 #50이 진행중 업무의
 * {@code action_progress_id} 재조회와 턴 실패 시 assistant 메시지 영속을 채웠다.
 *
 * <p>흐름: 후처리({@code nlu/postprocess}) → LLM 턴 파싱({@code nlu/llm}) → 큐 판단·승격
 * ({@code conversation/turn.TaskQueueOrchestrator}) → 진입 action 디스패치
 * ({@code conversation/turn.ActionDispatcher}) → 응답 조립({@code conversation/turn.ResponseAssembler})
 * → TTS({@code conversation/tts}) → 대화 이력 영속({@code conversation/message}).
 *
 * <p>★ 아직 뺀 것 — 사용자와 합의:
 * <ul>
 *   <li><b>잡담 응답 생성</b> — 문서 8절에 "🔲 잡담 응답의 길이 상한"으로 명시된 대로
 *       잡담 답변 자체가 아직 미정이다. 업무 후보가 없는 정상 발화는 임시로
 *       {@link ResponseTemplates#GREETING}만 돌려준다(지어낸 문구를 새로 만들지 않기 위함).</li>
 *   <li><b>OUT_OF_SCOPE 안내 대상</b>({@link ResponseTemplates#outOfScope(String)}의
 *       {@code referral})도 어디로 안내할지 정해진 값이 없어 같은 임시 경로를 탄다.</li>
 * </ul>
 * 반대로 실제로 동작하는 것: LLM 파싱, 카탈로그 기반 큐잉·승격, action 디스패치, 공감+템플릿
 * 조립, CHN-01/02 채널 판정 포트 호출, TTS, 세션·발화·응답의
 * {@code CONVERSATION_SESSION}/{@code CONVERSATION_MESSAGE}
 * 영속(성공·실패 모두)과 다음 턴을 위한 최근 대화 이력 조회, 그리고 업무가 진행중인 동안
 * 어떤 응답이 나가든 그 업무의 {@code action_progress_id}가 {@code context}에 계속 실린다.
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
    private final ChannelEvaluationPort channelEvaluationPort;
    private final HomeLocationPort homeLocationPort;
    private final ReservationDraftPort reservationDraftPort;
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
                                ChannelEvaluationPort channelEvaluationPort, HomeLocationPort homeLocationPort,
                                ReservationDraftPort reservationDraftPort, Clock clock) {
        this.sessionStore = sessionStore;
        this.sttPostprocessor = sttPostprocessor;
        this.turnParser = turnParser;
        this.catalogRepository = catalogRepository;
        this.taskQueueOrchestrator = taskQueueOrchestrator;
        this.actionDispatcher = actionDispatcher;
        this.ttsService = ttsService;
        this.turnResultRegistry = turnResultRegistry;
        this.conversationMessageService = conversationMessageService;
        this.channelEvaluationPort = channelEvaluationPort;
        this.homeLocationPort = homeLocationPort;
        this.reservationDraftPort = reservationDraftPort;
        this.clock = clock;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    public MessageAcceptedResponse accept(String userId, String deviceId, MessageRequest request) {
        Session session = resolveSession(userId, deviceId);
        session.nextTurnSeq(); // ★ POST /actions/{id}/help(이슈 #30)가 "직전 턴" 번호로 쓴다
        String requestId = newId("rq");
        pendingTurns.put(requestId, session);
        log.debug("발화 접수: device={} session={} requestId={}", deviceId, session.getSessionId(), requestId);
        int retryCount = request.sttMeta() == null || request.sttMeta().retryCount() == null
                ? 0 : Math.max(0, request.sttMeta().retryCount());
        session.setRealtimeSignals(session.getRealtimeSignals().addRetries(retryCount));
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
    private Session resolveSession(String userId, String deviceId) {
        String sessionKey = userId + ":" + deviceId;
        String rememberedId = sessionIdByDevice.get(sessionKey);
        if (rememberedId != null) {
            var existing = sessionStore.find(rememberedId);
            if (existing.filter(session -> session.getUserId().equals(userId)
                    && session.getDeviceId().equals(deviceId)).isPresent()) {
                return existing.get();
            }
        }
        Session session = sessionStore.create(userId, deviceId);
        sessionIdByDevice.put(sessionKey, session.getSessionId());
        conversationMessageService.startSession(session.getSessionId(), session.getUserId(), session.getStartedAt());
        return session;
    }

    private void processTurn(Session session, String requestId, String rawText) {
        Instant requestedAt = clock.instant();
        try {
            conversationMessageService.recordUserUtterance(
                    session.getSessionId(), session.getTurnSeq(), rawText, null, null, requestedAt);

            Envelope envelope = buildEnvelope(session, rawText);

            conversationMessageService.recordAssistantUtterance(session.getSessionId(), session.getTurnSeq(),
                    envelope.message(), MessageStatus.READY, null, requestedAt, clock.instant());
            turnResultRegistry.put(requestId, envelope);
        } catch (Exception e) {
            // ★ 문서 7절 "공통 원칙: 어떤 실패든 대화를 끊지 않는다" — 여기서 잡지 못한 예외까지
            //   전부 안전한 응답으로 바꾼다. 이슈 #50 — 실패한 턴도 FAILED 상태로 이력에 남긴다.
            log.warn("턴 처리 중 예상치 못한 오류 — 대화는 계속한다: {}", e.toString());
            Envelope fallback = Envelope.of(ResponseTemplates.EXECUTION_ERROR);
            recordAssistantUtteranceSafely(session, requestedAt, fallback.message(), MessageStatus.FAILED);
            turnResultRegistry.put(requestId, fallback);
        } finally {
            pendingTurns.remove(requestId);
        }
    }

    /**
     * 이슈 #50 — 실패 응답을 이력에 남기다가 또 실패해도(예: DB 장애) 사용자에게 나갈 응답에는
     * 영향을 주지 않는다. {@code processTurn}의 catch 블록 안에서만 쓴다.
     */
    private void recordAssistantUtteranceSafely(Session session, Instant requestedAt, String content, MessageStatus status) {
        try {
            conversationMessageService.recordAssistantUtterance(
                    session.getSessionId(), session.getTurnSeq(), content, status, null, requestedAt, clock.instant());
        } catch (Exception persistFailure) {
            log.warn("실패 응답을 이력에 남기는 것도 실패 — 무시하고 대화는 계속한다: {}", persistFailure.toString());
        }
    }

    /** package-private — 비동기 경유 없이 테스트가 한 턴의 결과를 바로 확인할 수 있게 한다. */
    Envelope buildEnvelope(Session session, String rawText) {
        if (isGoOfflineSelection(session, rawText)) {
            return createOfflineReservationDraft(session);
        }
        if (isContinueSelection(session, rawText)) {
            String taskInstanceId = inProgressQueueItem(session).orElseThrow().taskInstanceId();
            session.suppressChannelSuggestion(taskInstanceId);
            session.clearLastSystemQuestion();
            return new Envelope(ResponseTemplates.CHANNEL_SWITCH_DECLINE, null, null, currentContext(session));
        }
        if (containsConfusion(rawText)) {
            session.setRealtimeSignals(session.getRealtimeSignals().incrementConfusion());
        }
        PostprocessResult postprocess = sttPostprocessor.postprocess(rawText);
        TurnParseResult parsed = turnParser.parse(new TurnParseRequest(
                conversationMessageService.recentTurns(session.getSessionId(), RECENT_TURNS_LIMIT),
                session.getLastSystemQuestion() == null
                        ? null : session.getLastSystemQuestion().questionTextOrIntentSummary(),
                inProgressTaskTypeId(session),
                inProgressFields(session),
                LocalDate.now(clock.withZone(ZoneOffset.ofHours(9))),
                postprocess.normalizedText(),
                postprocess.rawText()
        ));

        TurnOutcome outcome = switch (parsed.safetyCategory() == null
                ? TurnParseResult.SafetyCategory.NORMAL : parsed.safetyCategory()) {
            case CRISIS -> new TurnOutcome(
                    ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.CRISIS), null, currentContext(session));
            case OUT_OF_SCOPE -> chitchatPlaceholder(session, parsed); // ★ referral 대상 미정, 클래스 상단 참고
            case NORMAL -> parsed.taskCandidates().isEmpty()
                    ? chitchatPlaceholder(session, parsed)
                    : handleTaskCandidates(session, parsed);
        };

        if ((parsed.safetyCategory() == null || parsed.safetyCategory() == TurnParseResult.SafetyCategory.NORMAL)) {
            outcome = applyChannelEvaluation(session, outcome);
        }

        Optional<String> audioUrl = ttsService.synthesizeToUrl(outcome.message());
        return new Envelope(outcome.message(), audioUrl.orElse(null), outcome.next(), outcome.context());
    }

    private TurnOutcome chitchatPlaceholder(Session session, TurnParseResult parsed) {
        return new TurnOutcome(
                ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.GREETING), null, currentContext(session));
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
            return chitchatPlaceholder(session, parsed); // ★ 후보는 있었지만 전부 카탈로그 매핑 실패
        }

        Optional<TaskQueueOrchestrator.Promotion> promotion = taskQueueOrchestrator.promoteNextIfIdle(session);
        if (promotion.isEmpty()) {
            // ★ 이미 진행중 업무가 있음 — 5-2절 "여러 업무" 문구로 큐에 넣었음을 알린다. 이슈 #50 —
            //   그 진행중 업무의 action_progress_id를 계속 context에 실어 보낸다.
            String message = ResponseAssembler.assemble(parsed.empathyLine(), ResponseTemplates.queueNextTask(firstEnqueued.label()));
            return new TurnOutcome(message, null, currentContext(session));
        }

        return dispatchEntryAction(session, promotion.get(), parsed.empathyLine());
    }

    private TurnOutcome dispatchEntryAction(Session session, TaskQueueOrchestrator.Promotion promotion, String empathyLine) {
        try {
            ActionRequest request = new ActionRequest(session.getUserId(), session.getDeviceId(), session.getSessionId(),
                    promotion.actionProgressId(), promotion.queueItem().taskInstanceId(), promotion.progressId(),
                    promotion.queueItem().slots(), Map.of());
            ActionOutcome outcome = actionDispatcher.dispatch(promotion.actionId(), request);
            String message = ResponseAssembler.assemble(empathyLine, outcome.message());
            boolean noMoreProgress = outcome.status() == ActionOutcome.Status.COMPLETED && outcome.next() == null;
            ActionProgressId nextProgressId = promotion.actionProgressId();
            if (outcome.status() == ActionOutcome.Status.AWAITING_GATE && outcome.next() != null) {
                nextProgressId = taskQueueOrchestrator.createGate(promotion.actionProgressId(),
                        ActionId.valueOf(outcome.next().id()));
            }
            TurnContext context = noMoreProgress ? null : new TurnContext(nextProgressId);
            return new TurnOutcome(message, outcome.next(), context);
        } catch (ApiException e) {
            // ★ 문서 7절 "업무 실행 중 백엔드 오류" 폴백. 등록되지 않은 action이거나
            //   도메인 핸들러가 처리 중 예외를 낸 경우에도 대화 자체는 끊지 않는다.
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

    /**
     * 이슈 #50 — 업무가 진행중이면 이번 턴에 그 업무를 직접 다루지 않았어도(잡담·CRISIS 등)
     * 그 {@code action_progress_id}를 계속 {@code context}에 실어 보낸다. 업무가 실제로
     * 끝났을 때만(→ {@link #dispatchEntryAction}의 {@code noMoreProgress}) {@code null}이
     * 나가 앱이 화면을 닫는다 — {@code TurnContext} 계약 참고.
     */
    private TurnContext currentContext(Session session) {
        return inProgressQueueItem(session)
                .map(TaskQueueItem::actionProgressId)
                .map(id -> new TurnContext(new ActionProgressId(id)))
                .orElse(null);
    }

    private TurnOutcome applyChannelEvaluation(Session session, TurnOutcome original) {
        return inProgressQueueItem(session).flatMap(item -> {
            var signals = session.getRealtimeSignals();
            return channelEvaluationPort.evaluate(new ChannelEvaluationPort.Request(
                    item.taskInstanceId(), signals.retryCount(), signals.confusionCount(), signals.helpCount(),
                    session.isChannelSuggestionSuppressed(item.taskInstanceId())));
        }).filter(ChannelEvaluationPort.Evaluation::suggestInPerson)
                .map(evaluation -> {
                    TaskQueueItem item = inProgressQueueItem(session).orElseThrow();
                    session.setLastSystemQuestion(new LastSystemQuestion(
                            item.taskInstanceId(), QuestionType.CONFIRM, ExpectedAnswerShape.FREE_TEXT,
                            "지점에서 도움받을지 계속 진행할지 선택"));
                    Map<String, Object> data = Map.of(
                            "task_summary", evaluation.taskSummary(),
                            "options", List.of(
                                    Map.of("id", "go_offline", "label", "지점에서 도움받기"),
                                    Map.of("id", "continue", "label", "계속 해보기")));
                    return new TurnOutcome(ResponseTemplates.CHANNEL_SWITCH_SUGGEST,
                            NextDirective.ofState(StateId.CHANNEL_SWITCH_SUGGESTED, data), currentContext(session));
                }).orElse(original);
    }

    private boolean isContinueSelection(Session session, String rawText) {
        LastSystemQuestion question = session.getLastSystemQuestion();
        return question != null
                && inProgressQueueItem(session)
                .map(TaskQueueItem::taskInstanceId)
                .filter(question.targetInstanceId()::equals)
                .isPresent()
                && ("continue".equals(rawText.trim()) || "계속 해보기".equals(rawText.trim()));
    }

    private boolean isGoOfflineSelection(Session session, String rawText) {
        LastSystemQuestion question = session.getLastSystemQuestion();
        return question != null
                && inProgressQueueItem(session)
                .map(TaskQueueItem::taskInstanceId)
                .filter(question.targetInstanceId()::equals)
                .isPresent()
                && ("go_offline".equals(rawText.trim()) || "지점에서 도움받기".equals(rawText.trim()));
    }

    private Envelope createOfflineReservationDraft(Session session) {
        HomeLocationPort.HomeLocation home = homeLocationPort.findHome(session.getUserId()).orElse(null);
        if (home == null) {
            return new Envelope(
                    "등록된 집 주소가 없어서 가까운 지점을 찾기 어려워요. 주소부터 등록해 주시겠어요?",
                    null, null, currentContext(session));
        }

        TaskQueueOrchestrator.ActiveProgress activeProgress = taskQueueOrchestrator.activeProgress(session).orElse(null);
        if (activeProgress == null) {
            return new Envelope(ResponseTemplates.EXECUTION_ERROR, null, null, currentContext(session));
        }

        ReservationDraftPort.DraftView draft = reservationDraftPort.createFromHome(
                session.getSessionId(), activeProgress.taskInstanceId(), activeProgress.progressId(),
                home.lat(), home.lng()).orElse(null);
        if (draft == null) {
            return new Envelope("지금은 예약 가능한 지점을 찾지 못했어요. 잠시 후 다시 해볼까요?",
                    null, null, currentContext(session));
        }

        session.suppressChannelSuggestion(activeProgress.taskInstanceId());
        session.clearLastSystemQuestion();
        Map<String, Object> data = Map.of("draft", Map.of(
                "org_id", draft.orgId(),
                "slot_id", draft.slotId(),
                "visit_datetime", draft.visitDatetime().toString(),
                "source", draft.source(),
                "time_estimated", draft.timeEstimated()));
        return new Envelope("네, 그럼 지점에 자리 잡아드릴게요.", null,
                NextDirective.ofState(StateId.RESERVATION_DRAFT_READY, data), currentContext(session));
    }

    private static boolean containsConfusion(String rawText) {
        return rawText.contains("모르겠어") || rawText.contains("이게 뭐야") || rawText.contains("잘 모르겠");
    }

    private static String newId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private record TurnOutcome(String message, NextDirective next, TurnContext context) {
    }
}

package com.kbieum.backend.conversation.api;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.contract.port.ChannelEvaluationPort;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.message.MessageStatus;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.turn.ActionDispatcher;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 이슈 #28 완료 조건: {@code ConversationMockService}를 대신해 실제 파싱→큐잉→디스패치→조립을
 * 배선한 {@link ConversationService}가 각 분기에서 옳은 응답을 만드는지 검증한다.
 *
 * <p>이슈 #37 완료 조건도 여기서 함께 검증한다: 새 세션이 {@code CONVERSATION_SESSION}에
 * 영속되는지, 발화 접수·턴 완료 시점에 {@code CONVERSATION_MESSAGE}가 기록되는지,
 * {@code buildEnvelope}이 최근 대화 이력을 LLM 파싱 요청에 실어 보내는지.
 *
 * <p>이슈 #50 완료 조건도 여기서 함께 검증한다: 업무가 진행중인 동안 잡담 등 관련 없는
 * 응답에도 그 업무의 {@code action_progress_id}가 계속 {@code context}에 실리는지, 턴 처리
 * 중 예외가 나도 {@code FAILED} 상태로 이력에 남는지.
 *
 * <p>외부 경계({@link TurnParser}·{@link ActionCatalogRepository}·{@link SttPostprocessor}·
 * {@link TtsService}·{@link ConversationMessageService})만 목으로 세우고,
 * {@link TaskQueueOrchestrator}·{@link ActionDispatcher}·{@link TurnResultRegistry}·
 * {@link SessionStore}는 실제 협력 객체를 그대로 조립한다 — {@link ActionControllerTest}와
 * 같은 방식이다.
 */
@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock
    private SttPostprocessor sttPostprocessor;
    @Mock
    private TurnParser turnParser;
    @Mock
    private ActionCatalogRepository catalogRepository;
    @Mock
    private TaskProgressPort taskProgressPort;
    @Mock
    private TtsService ttsService;
    @Mock
    private ConversationMessageService conversationMessageService;
    @Mock
    private ChannelEvaluationPort channelEvaluationPort;
    @Mock
    private HomeLocationPort homeLocationPort;
    @Mock
    private ReservationDraftPort reservationDraftPort;

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final SessionStore sessionStore = new SessionStore(Duration.ofMinutes(30), clock);
    private final ActionDispatcher actionDispatcher = new ActionDispatcher(List.of()); // ★ 등록된 핸들러 없음(레인 B·C 몫)
    private final TurnResultRegistry turnResultRegistry = new TurnResultRegistry();

    // ★ Mockito가 @Mock 필드를 채우는 시점이 필드 초기화보다 뒤라서(MockitoExtension은
    //   beforeEach 콜백에서 주입한다), taskProgressPort를 쓰는 이 협력 객체는 setUp()에서 만든다.
    private TaskQueueOrchestrator taskQueueOrchestrator;
    private ConversationService service;

    @BeforeEach
    void setUp() {
        taskQueueOrchestrator = new TaskQueueOrchestrator(taskProgressPort,
                new com.kbieum.backend.conversation.turn.ActionProgressStore());
        service = new ConversationService(sessionStore, sttPostprocessor, turnParser, catalogRepository,
                taskQueueOrchestrator, actionDispatcher, ttsService, turnResultRegistry, conversationMessageService,
                channelEvaluationPort, homeLocationPort, reservationDraftPort, clock);
        lenient().when(sttPostprocessor.postprocess(anyString()))
                .thenAnswer(inv -> new PostprocessResult(inv.getArgument(0), inv.getArgument(0), List.of()));
        lenient().when(ttsService.synthesizeToUrl(anyString())).thenReturn(Optional.empty());
        lenient().when(channelEvaluationPort.evaluate(any())).thenReturn(Optional.empty());
        lenient().when(taskProgressPort.currentStep(anyString())).thenReturn(new TaskProgressPort.StepView(
                "st_1", new com.kbieum.backend.contract.value.ProgressId("pg_1"), 1,
                ActionId.FIN_04_TRANSFER, List.of(), false, 0));
    }

    @Test
    void 업무_후보가_없으면_공감과_인사_템플릿을_이어붙인다() {
        Session session = sessionStore.create("dev_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(), "안녕하세요",
                TurnParseResult.SafetyCategory.NORMAL, "오늘 기분 좋아 보이세요."));

        Envelope envelope = service.buildEnvelope(session, "안녕");

        assertThat(envelope.message()).isEqualTo("오늘 기분 좋아 보이세요. " + ResponseTemplates.GREETING);
    }

    @Test
    void CRISIS_안전범주는_CRISIS_문구를_쓴다() {
        Session session = sessionStore.create("dev_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(), "",
                TurnParseResult.SafetyCategory.CRISIS, null));

        Envelope envelope = service.buildEnvelope(session, "몸이 너무 아파요");

        assertThat(envelope.message()).isEqualTo(ResponseTemplates.CRISIS);
    }

    @Test
    void 카탈로그에_있는_업무_후보는_큐잉_승격되고_등록된_핸들러가_없으면_EXECUTION_ERROR로_폴백한다() {
        Session session = sessionStore.create("dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("수취인", "금액"), List.of())));
        when(taskProgressPort.createInstance(any(), any(), any())).thenReturn("ti_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null,
                List.of(new TurnParseResult.TaskCandidate("FR-S-FIN-04", Map.of("수취인", "딸"), 0.9, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, "네, 도와드릴게요."));

        Envelope envelope = service.buildEnvelope(session, "딸한테 송금해줘");

        // ★ 지금 등록된 핸들러가 StubSelfAuthHandler(SELF_AUTH)뿐이라 FIN_04_TRANSFER 디스패치는
        //   NOT_FOUND → EXECUTION_ERROR 폴백을 탄다. 레인 B/C가 진짜 핸들러를 등록하면 이 경로는
        //   자연히 정상 응답 경로로 바뀐다.
        assertThat(envelope.message()).isEqualTo("네, 도와드릴게요. " + ResponseTemplates.EXECUTION_ERROR);
        assertThat(envelope.context()).isNotNull();
        assertThat(session.getInProgressQueueItemId()).isNotNull();
    }

    @Test
    void 카탈로그에_없는_taskTypeId면_후보를_건너뛰고_잡담으로_처리한다() {
        Session session = sessionStore.create("dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of());
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null,
                List.of(new TurnParseResult.TaskCandidate("UNKNOWN", Map.of(), 0.9, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, null));

        Envelope envelope = service.buildEnvelope(session, "뭔가 이상한 말");

        assertThat(envelope.message()).isEqualTo(ResponseTemplates.GREETING);
    }

    @Test
    void buildEnvelope은_최근_대화_이력을_조회해_LLM_파싱_요청에_그대로_싣는다() {
        Session session = sessionStore.create("dev_1");
        List<String> history = List.of("사용자: 안녕", "이음: 안녕하세요");
        when(conversationMessageService.recentTurns(eq(session.getSessionId()), eq(3))).thenReturn(history);
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(), "안녕하세요",
                TurnParseResult.SafetyCategory.NORMAL, null));

        service.buildEnvelope(session, "안녕");

        ArgumentCaptor<TurnParseRequest> captor = ArgumentCaptor.forClass(TurnParseRequest.class);
        verify(turnParser).parse(captor.capture());
        assertThat(captor.getValue().recentTurns()).isEqualTo(history);
    }

    @Test
    void 업무가_진행중이면_관련없는_잡담_턴에도_같은_action_progress_id가_context에_실린다() {
        Session session = sessionStore.create("dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("수취인", "금액"), List.of())));
        when(taskProgressPort.createInstance(any(), any(), any())).thenReturn("ti_1");
        when(turnParser.parse(any()))
                .thenReturn(new TurnParseResult(null,
                        List.of(new TurnParseResult.TaskCandidate("FR-S-FIN-04", Map.of("수취인", "딸"), 0.9, 1)),
                        null, TurnParseResult.SafetyCategory.NORMAL, "네, 도와드릴게요."))
                .thenReturn(new TurnParseResult(null, List.of(), "오늘 날씨 좋네요",
                        TurnParseResult.SafetyCategory.NORMAL, null));

        Envelope first = service.buildEnvelope(session, "딸한테 송금해줘"); // 승격됨(디스패치는 EXECUTION_ERROR로 폴백하지만 context는 채워짐)
        Envelope second = service.buildEnvelope(session, "오늘 날씨 어때"); // ★ 업무와 무관한 잡담

        assertThat(first.context()).isNotNull();
        // ★ 이슈 #50 — 이전에는 이 경로가 항상 context: null이라 앱이 진행중 업무 화면을 잘못 닫을 수 있었다.
        assertThat(second.context()).isEqualTo(first.context());
    }

    @Test
    void 진행중_비대면업무의_점수가_임계값_미만이면_대면전환_제안을_내린다() {
        Session session = sessionStore.create("dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("수취인", "금액"), List.of())));
        when(taskProgressPort.createInstance(any(), any(), any())).thenReturn("ti_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null,
                List.of(new TurnParseResult.TaskCandidate("FR-S-FIN-04", Map.of("수취인", "딸"), 0.9, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, null));
        when(channelEvaluationPort.evaluate(any())).thenReturn(Optional.of(
                new ChannelEvaluationPort.Evaluation(52.4, true, "송금")));

        Envelope envelope = service.buildEnvelope(session, "딸한테 송금해줘");

        assertThat(envelope.next().id()).isEqualTo(StateId.CHANNEL_SWITCH_SUGGESTED.value());
        assertThat(envelope.next().data()).containsEntry("task_summary", "송금");
        assertThat(envelope.next().data()).doesNotContainKeys("score", "reason");
    }

    @Test
    void 계속해보기를_고르면_같은_업무에서는_다시_제안하지_않는다() {
        Session session = sessionStore.create("dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("수취인", "금액"), List.of())));
        when(taskProgressPort.createInstance(any(), any(), any())).thenReturn("ti_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null,
                List.of(new TurnParseResult.TaskCandidate("FR-S-FIN-04", Map.of(), 0.9, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, null));
        when(channelEvaluationPort.evaluate(any())).thenAnswer(invocation -> {
            ChannelEvaluationPort.Request request = invocation.getArgument(0);
            return Optional.of(new ChannelEvaluationPort.Evaluation(
                    52.4, !request.continueRemotely(), "송금"));
        });

        Envelope suggestion = service.buildEnvelope(session, "송금해줘");
        Envelope declined = service.buildEnvelope(session, "continue");
        Envelope following = service.buildEnvelope(session, "계속 진행할게");

        assertThat(suggestion.next().id()).isEqualTo(StateId.CHANNEL_SWITCH_SUGGESTED.value());
        assertThat(declined.message()).isEqualTo(ResponseTemplates.CHANNEL_SWITCH_DECLINE);
        assertThat(following.next()).isNull();
        ArgumentCaptor<ChannelEvaluationPort.Request> captor =
                ArgumentCaptor.forClass(ChannelEvaluationPort.Request.class);
        verify(channelEvaluationPort, org.mockito.Mockito.atLeast(2)).evaluate(captor.capture());
        assertThat(captor.getAllValues().getLast().continueRemotely()).isTrue();
    }

    @Test
    void 지점에서_도움받기를_고르면_거주지_기준_예약_초안을_만든다() {
        Session session = sessionStore.create("us_1", "dev_1");
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("수취인", "금액"), List.of())));
        when(taskProgressPort.createInstance(any(), any(), any())).thenReturn("ti_1");
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null,
                List.of(new TurnParseResult.TaskCandidate("FR-S-FIN-04", Map.of(), 0.9, 1)),
                null, TurnParseResult.SafetyCategory.NORMAL, null));
        when(channelEvaluationPort.evaluate(any())).thenReturn(Optional.of(
                new ChannelEvaluationPort.Evaluation(52.4, true, "송금")));
        when(homeLocationPort.findHome("us_1"))
                .thenReturn(Optional.of(new HomeLocationPort.HomeLocation(37.0, 127.0)));
        when(reservationDraftPort.createFromHome(
                eq(session.getSessionId()), eq("ti_1"), eq(new com.kbieum.backend.contract.value.ProgressId("pg_1")),
                eq(37.0), eq(127.0)))
                .thenReturn(Optional.of(new ReservationDraftPort.DraftView(
                        "org_1", "sl_1", OffsetDateTime.parse("2026-09-10T09:00:00+09:00"),
                        "auto_nearest", null, false)));

        Envelope suggestion = service.buildEnvelope(session, "송금해줘");
        Envelope selected = service.buildEnvelope(session, "go_offline");

        assertThat(suggestion.next().id()).isEqualTo(StateId.CHANNEL_SWITCH_SUGGESTED.value());
        assertThat(selected.message()).isEqualTo("네, 그럼 지점에 자리 잡아드릴게요.");
        assertThat(selected.next().id()).isEqualTo(StateId.RESERVATION_DRAFT_READY.value());
        assertThat(selected.next().data()).containsKey("draft");
        verify(reservationDraftPort).createFromHome(
                eq(session.getSessionId()), eq("ti_1"),
                eq(new com.kbieum.backend.contract.value.ProgressId("pg_1")), eq(37.0), eq(127.0));
    }

    @Test
    void accept은_요청을_접수하고_처리가_끝나면_poll이_ready를_돌려준다() throws InterruptedException {
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(), "안녕",
                TurnParseResult.SafetyCategory.NORMAL, null));
        ReflectionTestUtils.setField(service, "pollAfterMs", 500L);

        MessageAcceptedResponse accepted = service.accept("us_1", "dev_1", new MessageRequest("안녕", null));

        assertThat(accepted.sessionId()).isNotBlank();
        assertThat(accepted.requestId()).isNotBlank();
        assertThat(accepted.pollAfterMs()).isEqualTo(500L);

        TurnPollResponse result = awaitReady(accepted.requestId());

        assertThat(result.status()).isEqualTo(TurnPollResponse.Status.READY);
        assertThat(result.message()).isEqualTo(ResponseTemplates.GREETING);
    }

    @Test
    void accept은_새_세션을_영속하고_발화_접수와_턴_완료_시점에_대화_이력을_기록한다() throws InterruptedException {
        when(turnParser.parse(any())).thenReturn(new TurnParseResult(null, List.of(), "안녕",
                TurnParseResult.SafetyCategory.NORMAL, null));

        MessageAcceptedResponse accepted = service.accept("us_1", "dev_1", new MessageRequest("안녕하세요", null));
        awaitReady(accepted.requestId());

        verify(conversationMessageService).startSession(eq(accepted.sessionId()), eq("us_1"), any());
        verify(conversationMessageService).recordUserUtterance(
                eq(accepted.sessionId()), eq(1), eq("안녕하세요"), eq(null), eq(null), any());
        verify(conversationMessageService).recordAssistantUtterance(
                eq(accepted.sessionId()), eq(1), eq(ResponseTemplates.GREETING), eq(MessageStatus.READY), eq(null), any(), any());
    }

    @Test
    void 턴_처리_중_예외가_나도_안전한_응답과_함께_FAILED_상태로_이력에_남는다() throws InterruptedException {
        when(turnParser.parse(any())).thenThrow(new RuntimeException("LLM 연동 장애 시뮬레이션"));

        MessageAcceptedResponse accepted = service.accept("us_1", "dev_1", new MessageRequest("송금해줘", null));
        TurnPollResponse result = awaitReady(accepted.requestId());

        assertThat(result.status()).isEqualTo(TurnPollResponse.Status.READY);
        assertThat(result.message()).isEqualTo(ResponseTemplates.EXECUTION_ERROR);
        verify(conversationMessageService).recordAssistantUtterance(
                eq(accepted.sessionId()), eq(1), eq(ResponseTemplates.EXECUTION_ERROR), eq(MessageStatus.FAILED), eq(null), any(), any());
    }

    @Test
    void 존재하지_않는_requestId는_failed다() {
        TurnPollResponse response = service.poll("rq_no_such_thing");

        assertThat(response.status()).isEqualTo(TurnPollResponse.Status.FAILED);
    }

    private TurnPollResponse awaitReady(String requestId) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            TurnPollResponse response = service.poll(requestId);
            if (response.status() != TurnPollResponse.Status.PROCESSING) {
                return response;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("턴 처리가 시간 내에 끝나지 않았다");
    }
}

package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.conversation.message.ConversationMessageService;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.tts.TtsService;
import com.kbieum.backend.nlu.catalog.ActionCatalogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 이슈 #6 완료 조건 3: "SELF_AUTH 등 ActionHandler 스텁으로 전체 왕복
 * (POST /actions/{id}/complete 등)이 동작"을 검증한다.
 *
 * <p>Spring 컨텍스트 없이 실제 협력 객체({@link ActionDispatcher}·{@link ActionProgressStore}·
 * {@link TurnResumePortImpl}와 테스트용 핸들러를 직접 조립해 왕복을 확인한다 —
 * 스텁 하나까지 전부 진짜 코드라 목(mock)이 필요 없다.
 */
class ActionControllerTest {

    private final ActionProgressStore actionProgressStore = new ActionProgressStore();
    private final TurnResultRegistry turnResultRegistry = new TurnResultRegistry();
    private final ActionDispatcher actionDispatcher =
            new ActionDispatcher(List.of(new TestSelfAuthHandler()));
    private final TurnResumePortImpl turnResumePort = new TurnResumePortImpl(turnResultRegistry);
    private final ActionCatalogRepository catalogRepository = mock(ActionCatalogRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final SessionStore sessionStore = new SessionStore(Duration.ofMinutes(30), clock);
    private final ConversationMessageService conversationMessageService = mock(ConversationMessageService.class);
    private final TtsService ttsService = mock(TtsService.class);
    private final AccountAccessAuthPort accessAuthPort = authenticatedAccess();

    private final ActionController controller = newController();

    @Test
    void PIN이_맞으면_202와_함께_폴링_결과가_준비된다() {
        ActionProgressId apId = actionProgressStore.create("us_1", "cs_1", ActionId.SELF_AUTH);

        ResponseEntity<ActionAcceptedResponse> response = controller.complete(
                apId.value(), "Bearer access", "us_1", Map.of("secret", "0000"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String requestId = response.getBody().requestId();
        assertThat(requestId).isNotBlank();

        var envelope = turnResultRegistry.find(requestId);
        assertThat(envelope).isPresent();
        assertThat(envelope.get().message()).isEqualTo("확인됐어요.");
    }

    @Test
    void PIN이_틀리면_동기_401_AUTH_FAILED다() {
        ActionProgressId apId = actionProgressStore.create("us_1", "cs_1", ActionId.SELF_AUTH);

        assertThatThrownBy(() -> controller.complete(
                apId.value(), "Bearer access", "us_1", Map.of("secret", "9999")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 존재하지_않는_action_progress_id는_404다() {
        assertThatThrownBy(() -> controller.complete(
                "ap_no_such_thing", "Bearer access", "us_1", Map.of()))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 예외_핸들러가_ApiException을_문서화된_형태로_바꾼다() {
        ApiException ex = new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다");

        ResponseEntity<Map<String, Object>> response = controller.handleApiException(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(401);
        @SuppressWarnings("unchecked")
        Map<String, Object> error = (Map<String, Object>) response.getBody().get("error");
        assertThat(error.get("code")).isEqualTo("AUTH_FAILED");
    }

    @Test
    void 도움요청은_세션의_실시간_도움신호를_누적한다() {
        var session = sessionStore.create("dev_help");
        ActionProgressId apId = actionProgressStore.create(
                session.getUserId(), session.getSessionId(), ActionId.FIN_04_TRANSFER);
        when(ttsService.synthesizeToUrl(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(java.util.Optional.empty());

        controller.help(apId.value());

        assertThat(session.getRealtimeSignals().helpCount()).isEqualTo(1);
    }

    private ActionController newController() {
        return newController(actionDispatcher);
    }

    private ActionController newController(ActionDispatcher dispatcher) {
        ActionController controller = new ActionController(actionProgressStore, dispatcher, turnResumePort,
                catalogRepository, sessionStore, conversationMessageService, ttsService, turnResultRegistry, clock,
                accessAuthPort);
        ReflectionTestUtils.setField(controller, "pollAfterMs", 500L);
        return controller;
    }

    @Test
    void 완료된_action을_다시_제출하면_409다() {
        ActionProgressId apId = actionProgressStore.create("us_1", "cs_1", ActionId.SELF_AUTH);
        controller.complete(apId.value(), "Bearer access", "us_1", Map.of("secret", "0000"));

        assertThatThrownBy(() -> controller.complete(
                apId.value(), "Bearer access", "us_1", Map.of("secret", "0000")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code())
                        .isEqualTo(ErrorCode.ACTION_ALREADY_COMPLETED));
    }

    @Test
    void 송금_action이_SELF_AUTH를_요구하고_인증완료후_원_action을_재개한다() {
        ActionController gateController = newController(new ActionDispatcher(List.of(
                new TestTransferHandler(), new TestSelfAuthHandler())));
        ActionProgressId transferId = actionProgressStore.create(
                "us_1", "us_1", "cs_1", ActionId.FIN_04_TRANSFER,
                Map.of("recipient", "딸", "amount", 50000), "ti_1", new ProgressId("pg_1"), null);

        var gateResponse = gateController.complete(
                transferId.value(), "Bearer access", "us_1", Map.of());
        var gateEnvelope = turnResultRegistry.find(gateResponse.getBody().requestId()).orElseThrow();
        ActionProgressId gateId = gateEnvelope.context().actionProgressId();

        assertThat(gateEnvelope.next().id()).isEqualTo(ActionId.SELF_AUTH.value());
        assertThat(actionProgressStore.find(gateId)).get()
                .extracting(ActionProgressStore.Entry::parentActionProgressId)
                .isEqualTo(transferId);

        var completedResponse = gateController.complete(
                gateId.value(), "Bearer access", "us_1", Map.of("secret", "0000"));
        var completedEnvelope = turnResultRegistry.find(completedResponse.getBody().requestId()).orElseThrow();

        assertThat(completedEnvelope.message()).isEqualTo("송금했어요.");
        assertThat(completedEnvelope.next().id()).isEqualTo(StateId.TRANSFER_COMPLETED.value());
        assertThat(completedEnvelope.context()).isNull();
        assertThat(actionProgressStore.find(gateId).orElseThrow().completed()).isTrue();
        assertThat(actionProgressStore.find(transferId).orElseThrow().completed()).isTrue();
    }

    private static AccountAccessAuthPort authenticatedAccess() {
        AccountAccessAuthPort port = mock(AccountAccessAuthPort.class);
        when(port.authenticate("access", "us_1")).thenReturn("us_1");
        return port;
    }

    private static final class TestSelfAuthHandler implements ActionHandler {
        public ActionId supports() { return ActionId.SELF_AUTH; }
        public ActionOutcome complete(ActionRequest request) {
            if (!"0000".equals(request.transientFields().get("secret"))) {
                throw new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다");
            }
            return new ActionOutcome(ActionOutcome.Status.COMPLETED, "확인됐어요.", null, List.of());
        }
    }


    private static final class TestTransferHandler implements ActionHandler {
        public ActionId supports() { return ActionId.FIN_04_TRANSFER; }
        public ActionOutcome complete(ActionRequest request) {
            if (ActionId.SELF_AUTH.value().equals(request.transientFields().get("_completed_gate"))) {
                return new ActionOutcome(ActionOutcome.Status.COMPLETED, "송금했어요.",
                        NextDirective.ofState(StateId.TRANSFER_COMPLETED, Map.of()), List.of());
            }
            return new ActionOutcome(ActionOutcome.Status.AWAITING_GATE, "본인 확인이 필요해요.",
                    NextDirective.ofAction(ActionId.SELF_AUTH, Map.of()), List.of());
        }
    }
}

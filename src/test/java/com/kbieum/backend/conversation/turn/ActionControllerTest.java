package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.value.ActionProgressId;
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
 * {@link TurnResumePortImpl}·{@link StubSelfAuthHandler})를 직접 조립해 왕복을 확인한다 —
 * 스텁 하나까지 전부 진짜 코드라 목(mock)이 필요 없다.
 */
class ActionControllerTest {

    private final ActionProgressStore actionProgressStore = new ActionProgressStore();
    private final TurnResultRegistry turnResultRegistry = new TurnResultRegistry();
    private final ActionDispatcher actionDispatcher =
            new ActionDispatcher(List.of(new StubSelfAuthHandler()));
    private final TurnResumePortImpl turnResumePort = new TurnResumePortImpl(turnResultRegistry);
    private final ActionCatalogRepository catalogRepository = mock(ActionCatalogRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final SessionStore sessionStore = new SessionStore(Duration.ofMinutes(30), clock);
    private final ConversationMessageService conversationMessageService = mock(ConversationMessageService.class);
    private final TtsService ttsService = mock(TtsService.class);

    private final ActionController controller = newController();

    @Test
    void PIN이_맞으면_202와_함께_폴링_결과가_준비된다() {
        ActionProgressId apId = actionProgressStore.create("us_1", "cs_1", ActionId.SELF_AUTH);

        ResponseEntity<ActionAcceptedResponse> response = controller.complete(apId.value(), Map.of("secret", "0000"));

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

        assertThatThrownBy(() -> controller.complete(apId.value(), Map.of("secret", "9999")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 존재하지_않는_action_progress_id는_404다() {
        assertThatThrownBy(() -> controller.complete("ap_no_such_thing", Map.of()))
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
        ActionController controller = new ActionController(actionProgressStore, actionDispatcher, turnResumePort,
                catalogRepository, sessionStore, conversationMessageService, ttsService, turnResultRegistry, clock);
        ReflectionTestUtils.setField(controller, "pollAfterMs", 500L);
        return controller;
    }
}

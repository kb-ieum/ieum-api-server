package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 이슈 #6 완료 조건 5: "action 추가 시 허브 코드를 수정하지 않고 구현체 등록만으로
 * 확장되는지"를 검증한다. {@link ActionDispatcher}가 {@code List<ActionHandler>}를
 * {@code supports()} 기준 맵으로만 만드는지, 그리고 등록 없는 action은 어떻게 되는지 본다.
 */
class ActionDispatcherTest {

    @Test
    void supports로_등록한_핸들러에게_그대로_위임한다() {
        FakeHandler selfAuth = new FakeHandler(ActionId.SELF_AUTH, "본인확인 완료");
        FakeHandler transfer = new FakeHandler(ActionId.FIN_04_TRANSFER, "송금 완료");
        ActionDispatcher dispatcher = new ActionDispatcher(List.of(selfAuth, transfer));

        ActionOutcome outcome = dispatcher.dispatch(ActionId.FIN_04_TRANSFER, requestFor(ActionId.FIN_04_TRANSFER));

        assertThat(outcome.message()).isEqualTo("송금 완료");
        assertThat(selfAuth.called).isFalse();
        assertThat(transfer.called).isTrue();
    }

    @Test
    void 핸들러가_없는_action은_NOT_FOUND다() {
        ActionDispatcher dispatcher = new ActionDispatcher(List.of());

        assertThatThrownBy(() -> dispatcher.dispatch(ActionId.SELF_AUTH, requestFor(ActionId.SELF_AUTH)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 핸들러_두_개를_등록해도_허브는_맵_하나로만_디스패치한다() {
        // ★ 완료 조건 5 — 새 action(LIFE_01_SCHEDULE)을 추가할 때 ActionDispatcher 코드를
        //   고치지 않고 List<ActionHandler>에 구현체 하나만 더하면 된다는 것을 보여준다.
        FakeHandler schedule = new FakeHandler(ActionId.LIFE_01_SCHEDULE, "일정 등록 완료");
        ActionDispatcher dispatcher = new ActionDispatcher(List.of(schedule));

        ActionOutcome outcome = dispatcher.dispatch(ActionId.LIFE_01_SCHEDULE, requestFor(ActionId.LIFE_01_SCHEDULE));

        assertThat(outcome.message()).isEqualTo("일정 등록 완료");
    }

    private static ActionRequest requestFor(ActionId actionId) {
        return new ActionRequest("us_1", "dev_1", "cs_1", null, null, null, Map.of(), Map.of());
    }

    private static final class FakeHandler implements ActionHandler {
        private final ActionId actionId;
        private final String message;
        private boolean called = false;

        private FakeHandler(ActionId actionId, String message) {
            this.actionId = actionId;
            this.message = message;
        }

        @Override
        public ActionId supports() {
            return actionId;
        }

        @Override
        public ActionOutcome complete(ActionRequest request) {
            called = true;
            return new ActionOutcome(ActionOutcome.Status.COMPLETED, message, null, List.of());
        }
    }
}

package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * ★ 임시 스텁 — docs/backend/09-build-order.md 2절 "남의 포트는 자기 테스트용 스텁으로
 * 대체한다 — 상대 완성을 기다리지 않는다."
 *
 * <p>channel(레인 B)이 {@code TASK_INSTANCE}/{@code TASK_STEP_PROGRESS}를 실제로 영속화하는
 * {@link TaskProgressPort} 구현체를 붙이면 이 클래스는 지운다(빈이 두 개가 되어 충돌한다).
 * 이슈 #6은 pending→in_progress 전환이 이 포트를 정말로 호출하는지만 증명하면 되므로,
 * 인스턴스 ID를 발급할 뿐 아무것도 저장하지 않는다.
 */
@Component
public class StubTaskProgressPort implements TaskProgressPort {

    @Override
    public String createInstance(String userId, String sessionId, ActionId actionId) {
        return "ti_" + newLocalId();
    }

    @Override
    public StepView currentStep(String taskInstanceId) {
        throw new UnsupportedOperationException("channel(레인 B) 구현 전 — 스텁이 지원하지 않는 조회");
    }

    @Override
    public void completeStep(ProgressId progressId) {
        // 스텁 — 아무것도 하지 않는다.
    }

    @Override
    public void failStep(ProgressId progressId) {
        // 스텁 — 아무것도 하지 않는다.
    }

    @Override
    public void abandonInstance(String taskInstanceId) {
        // 스텁 — 아무것도 하지 않는다.
    }

    @Override
    public void recordAction(ActionProgressId apId, ActionId id, Map<String, Object> payload, boolean success) {
        // 스텁 — 아무것도 하지 않는다.
    }

    private static String newLocalId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}

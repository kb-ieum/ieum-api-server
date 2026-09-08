package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.conversation.session.QueueItemStatus;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.session.TaskQueueItem;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이슈 #6 완료 조건 1·2·4를 검증한다:
 * <ol>
 *   <li>한 세션에서 {@code in_progress}는 동시에 최대 1개</li>
 *   <li>장소가 확정되는 일정류(FR-S-LIFE-01)를 다른 후보보다 먼저 처리</li>
 *   <li>{@code pending → in_progress} 전환이 {@code TASK_INSTANCE} 생성 시점과 일치</li>
 * </ol>
 */
class TaskQueueOrchestratorTest {

    private final SessionStore sessionStore = new SessionStore(Duration.ofMinutes(30),
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void 큐가_비어있으면_승격할_것이_없다() {
        Session session = sessionStore.create("us_1");
        TaskQueueOrchestrator orchestrator = new TaskQueueOrchestrator(new FakeTaskProgressPort(), new ActionProgressStore());

        assertThat(orchestrator.promoteNextIfIdle(session)).isEmpty();
    }

    @Test
    void 후보_하나면_바로_승격되고_TASK_INSTANCE가_생긴다() {
        Session session = sessionStore.create("us_1");
        FakeTaskProgressPort taskProgressPort = new FakeTaskProgressPort();
        TaskQueueOrchestrator orchestrator = new TaskQueueOrchestrator(taskProgressPort, new ActionProgressStore());

        orchestrator.enqueue(session, "FR-S-FIN-04", ActionId.FIN_04_TRANSFER,
                Map.of("수취인", "딸"), 0.92, 1, Instant.now());

        Optional<TaskQueueOrchestrator.Promotion> promotion = orchestrator.promoteNextIfIdle(session);

        assertThat(promotion).isPresent();
        assertThat(promotion.get().queueItem().status()).isEqualTo(QueueItemStatus.IN_PROGRESS);
        assertThat(promotion.get().queueItem().taskInstanceId()).isNotBlank();
        assertThat(promotion.get().actionId()).isEqualTo(ActionId.FIN_04_TRANSFER);
        assertThat(promotion.get().actionProgressId()).isNotNull();
        // ★ 이슈 #50 — 승격 시 만든 action_progress_id가 큐 항목에도 남아야 다음 턴에 재조회할 수 있다.
        assertThat(promotion.get().queueItem().actionProgressId())
                .isEqualTo(promotion.get().actionProgressId().value());
        assertThat(taskProgressPort.createInstanceCalls).isEqualTo(1);
        assertThat(session.getInProgressQueueItemId()).isEqualTo(promotion.get().queueItem().queueItemId());
    }

    @Test
    void in_progress가_있으면_더_승격하지_않는다() {
        Session session = sessionStore.create("us_1");
        TaskQueueOrchestrator orchestrator = new TaskQueueOrchestrator(new FakeTaskProgressPort(), new ActionProgressStore());
        orchestrator.enqueue(session, "FR-S-FIN-04", ActionId.FIN_04_TRANSFER, Map.of(), 0.9, 1, Instant.now());
        orchestrator.enqueue(session, "FR-S-FIN-05", ActionId.FIN_05_BILLPAY, Map.of(), 0.9, 2, Instant.now());

        orchestrator.promoteNextIfIdle(session); // 첫 번째가 in_progress로

        assertThat(orchestrator.promoteNextIfIdle(session)).isEmpty(); // ★ 완료 조건 1
        long inProgressCount = session.getTaskQueue().stream()
                .filter(item -> item.status() == QueueItemStatus.IN_PROGRESS)
                .count();
        assertThat(inProgressCount).isEqualTo(1);
    }

    @Test
    void 장소가_확정되는_일정류가_먼저_언급된_업무보다_먼저_승격된다() {
        Session session = sessionStore.create("us_1");
        TaskQueueOrchestrator orchestrator = new TaskQueueOrchestrator(new FakeTaskProgressPort(), new ActionProgressStore());

        // 발화 언급 순서상으로는 송금(1)이 먼저지만, 장소 확정 일정(LIFE)이 먼저 처리돼야 한다.
        orchestrator.enqueue(session, "FR-S-FIN-04", ActionId.FIN_04_TRANSFER, Map.of(), 0.9, 1, Instant.now());
        orchestrator.enqueue(session, "FR-S-LIFE-01", ActionId.LIFE_01_SCHEDULE, Map.of(), 0.9, 2, Instant.now());

        Optional<TaskQueueOrchestrator.Promotion> promotion = orchestrator.promoteNextIfIdle(session);

        assertThat(promotion).isPresent();
        assertThat(promotion.get().queueItem().taskTypeId()).isEqualTo("FR-S-LIFE-01"); // ★ 완료 조건 2
    }

    private static final class FakeTaskProgressPort implements TaskProgressPort {
        private int createInstanceCalls = 0;

        @Override
        public String createInstance(String userId, String sessionId, ActionId actionId) {
            createInstanceCalls++;
            return "ti_fake_" + createInstanceCalls;
        }

        @Override
        public StepView currentStep(String taskInstanceId) {
            return new StepView("st_1", new com.kbieum.backend.contract.value.ProgressId("pg_1"),
                    1, ActionId.FIN_04_TRANSFER, java.util.List.of(), false, 0);
        }

        @Override
        public void completeStep(com.kbieum.backend.contract.value.ProgressId progressId) {
        }

        @Override
        public void failStep(com.kbieum.backend.contract.value.ProgressId progressId) {
        }

        @Override
        public void abandonInstance(String taskInstanceId) {
        }

        @Override
        public void recordAction(com.kbieum.backend.contract.value.ActionProgressId apId, ActionId id,
                                  Map<String, Object> payload, boolean success) {
        }
    }
}

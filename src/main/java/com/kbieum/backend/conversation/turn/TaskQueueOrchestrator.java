package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.conversation.session.QueueItemStatus;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.TaskQueueItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 대화 오케스트레이터의 업무 큐 판단 — docs/backend/04-conversation-pipeline.md 4절.
 * 이슈 #6 완료 조건 1·2·4를 이 클래스가 구현한다.
 *
 * <p>★ 큐 항목({@link TaskQueueItem})은 {@code task_type_id}만 들고 있고 진입
 * {@link ActionId}는 없다(docs/backend/03-database.md 7절 스키마와 1:1). 실제로는
 * {@code task_type_id → action_id} 매핑이 {@code ACTION_MASTER}·{@code TASK_STEP}
 * 조인에서 나오는데, 그 카탈로그 조회(nlu/catalog)는 LLM 파싱(이슈 #4, 이번엔 보류)과
 * 함께 붙는다. 그래서 이 이슈에서는 <b>큐에 넣는 쪽이 진입 action을 함께 전달</b>하고,
 * 이 클래스는 그것을 {@code queueItemId} 기준 사이드 테이블로만 들고 있는다.
 * 이 가정은 #4가 붙으면 자연히 사라진다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskQueueOrchestrator {

    private final TaskProgressPort taskProgressPort;
    private final ActionProgressStore actionProgressStore;

    private final Map<String, ActionId> entryActionByQueueItem = new ConcurrentHashMap<>();

    /** 새 후보 하나를 그 세션의 큐에 {@code pending}으로 추가한다. DB에는 아무것도 남기지 않는다(영속화 경계는 승격 시점). */
    public TaskQueueItem enqueue(Session session, String taskTypeId, ActionId entryAction,
                                  Map<String, Object> slots, double confidence, int mentionOrder, Instant now) {
        Optional<TaskQueueItem> existing = session.getTaskQueue().stream()
                .filter(item -> item.status() == QueueItemStatus.PENDING)
                .filter(item -> item.taskTypeId().equals(taskTypeId))
                .findFirst();
        if (existing.isPresent()) {
            log.debug("이미 대기중인 taskTypeId — 중복 추가하지 않음: session={} taskTypeId={}",
                    session.getSessionId(), taskTypeId);
            return existing.get();
        }
        String queueItemId = "tq_" + newLocalId();
        TaskQueueItem item = new TaskQueueItem(queueItemId, taskTypeId, QueueItemStatus.PENDING,
                slots, confidence, now, mentionOrder, null, null);
        session.getTaskQueue().add(item);
        entryActionByQueueItem.put(queueItemId, entryAction);
        log.debug("큐 항목 추가: session={} taskTypeId={} entryAction={}", session.getSessionId(), taskTypeId, entryAction);
        return item;
    }

    /**
     * 진행중 업무가 없으면 대기열에서 하나 골라 승격한다(4-2·4-3절 처리 순서).
     * 승격 = 영속화 경계 — {@link TaskProgressPort#createInstance}로 {@code TASK_INSTANCE}를
     * 만들고, 그 진입 action의 {@code ACTION_PROGRESS}도 함께 만든다.
     *
     * @return 승격된 항목이 없으면(진행중 업무가 이미 있거나 큐가 비었으면) empty.
     */
    public Optional<Promotion> promoteNextIfIdle(Session session) {
        if (session.getInProgressQueueItemId() != null) {
            return Optional.empty(); // ★ 완료 조건 1 — in_progress는 세션당 최대 1개
        }

        List<TaskQueueItem> pending = sortedPending(session);
        if (pending.isEmpty()) {
            return Optional.empty();
        }

        TaskQueueItem chosen = pending.get(0);
        ActionId entryAction = entryActionByQueueItem.get(chosen.queueItemId());

        String taskInstanceId = taskProgressPort.createInstance(session.getUserId(), session.getSessionId(), entryAction);
        TaskProgressPort.StepView step = taskProgressPort.currentStep(taskInstanceId);

        // ★ 발화에서 이미 채워진 슬롯(voice)을 초기값으로 함께 넘긴다 — GET/PATCH .../fields(이슈 #30)가
        //   이 값을 그대로 보여줄 수 있어야 한다.
        ActionProgressId actionProgressId = actionProgressStore.create(
                session.getUserId(), session.getDeviceId(), session.getSessionId(), entryAction, chosen.slots(),
                taskInstanceId, step.progressId(), null);

        TaskQueueItem promoted = new TaskQueueItem(chosen.queueItemId(), chosen.taskTypeId(),
                QueueItemStatus.IN_PROGRESS, chosen.slots(), chosen.confidence(), chosen.createdAt(),
                chosen.mentionOrder(), taskInstanceId, actionProgressId.value());
        replace(session, chosen, promoted);
        session.setInProgressQueueItemId(promoted.queueItemId());

        log.debug("큐 항목 승격: session={} queueItemId={} taskInstanceId={} entryAction={}",
                session.getSessionId(), promoted.queueItemId(), taskInstanceId, entryAction);
        return Optional.of(new Promotion(promoted, entryAction, actionProgressId, step.progressId()));
    }

    /**
     * 승격하지 않고 "다음에 어떤 업무가 나갈지"만 미리 본다 — 4-3절 "가벼운 확인"을
     * 하기 전에 물어볼 업무 이름이 필요한 곳({@code ConversationService})에서 쓴다.
     * 영속화 경계(4-4절)를 건드리지 않는다 — {@link #promoteNextIfIdle}만 그 경계를 넘는다.
     */
    public Optional<TaskQueueItem> peekNextPending(Session session) {
        if (session.getInProgressQueueItemId() != null) {
            return Optional.empty();
        }
        List<TaskQueueItem> pending = sortedPending(session);
        return pending.isEmpty() ? Optional.empty() : Optional.of(pending.get(0));
    }

    private List<TaskQueueItem> sortedPending(Session session) {
        return session.getTaskQueue().stream()
                .filter(item -> item.status() == QueueItemStatus.PENDING)
                .sorted(Comparator
                        .comparingInt((TaskQueueItem item) -> isLocationConfirmingSchedule(item.taskTypeId()) ? 0 : 1)
                        .thenComparingInt(TaskQueueItem::mentionOrder))
                .toList();
    }

    /** ★ 4-2절 1항 — 장소가 확정되는 일정류를 다른 후보보다 먼저 처리한다. 닫힌 집합 룰: 지금은 FR-S-LIFE-01 하나뿐이다. */
    private static boolean isLocationConfirmingSchedule(String taskTypeId) {
        return "FR-S-LIFE-01".equals(taskTypeId);
    }

    private void replace(Session session, TaskQueueItem oldItem, TaskQueueItem newItem) {
        List<TaskQueueItem> queue = session.getTaskQueue();
        int index = queue.indexOf(oldItem);
        if (index >= 0) {
            queue.set(index, newItem);
        }
    }

    public ActionProgressId createGate(ActionProgressId parentId, ActionId gate) {
        ActionProgressStore.Entry parent = actionProgressStore.find(parentId)
                .orElseThrow(() -> new IllegalStateException("원 action을 찾을 수 없습니다"));
        return actionProgressStore.create(parent.userId(), parent.deviceId(), parent.sessionId(), gate, Map.of(),
                parent.taskInstanceId(), parent.progressId(), parentId);
    }

    /** 현재 진행중인 업무를 방문 예약 초안으로 넘길 때 필요한 영속 식별자를 돌려준다. */
    public Optional<ActiveProgress> activeProgress(Session session) {
        String queueItemId = session.getInProgressQueueItemId();
        if (queueItemId == null) {
            return Optional.empty();
        }
        return session.getTaskQueue().stream()
                .filter(item -> item.queueItemId().equals(queueItemId))
                .findFirst()
                .flatMap(item -> actionProgressStore.find(new ActionProgressId(item.actionProgressId()))
                        .map(entry -> new ActiveProgress(item.taskInstanceId(), entry.progressId())));
    }

    private static String newLocalId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    public record Promotion(TaskQueueItem queueItem, ActionId actionId, ActionProgressId actionProgressId,
                            ProgressId progressId) {
    }

    public record ActiveProgress(String taskInstanceId, ProgressId progressId) {
    }
}

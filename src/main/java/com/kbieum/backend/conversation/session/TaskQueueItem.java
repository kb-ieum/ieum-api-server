package com.kbieum.backend.conversation.session;

import java.time.Instant;
import java.util.Map;

/**
 * {@code Session.task_queue}의 항목 하나. docs/backend/03-database.md 7절.
 *
 * <p>★ 영속화 경계: {@code status}가 {@link QueueItemStatus#IN_PROGRESS}로 바뀌는 순간(=
 * 사용자가 "네"라고 한 순간)부터만 {@code TASK_INSTANCE}로 DB에 남는다. 지나가듯 언급만 된
 * 항목은 세션 종료·큐 제거 시 흔적 없이 사라진다.
 *
 * @param queueItemId      세션 로컬 식별자
 * @param taskTypeId       {@code FR-S-FIN-04} 같은 업무유형 ID
 * @param status           pending | in_progress
 * @param slots            파싱된 슬롯 값 (예: "수취인" → "딸")
 * @param confidence       LLM이 매긴 확신도
 * @param createdAt        발화에서 감지된 시각
 * @param mentionOrder     한 턴에 여러 업무가 감지됐을 때의 언급 순서
 * @param taskInstanceId   in_progress로 전환된 뒤 연결되는 {@code TASK_INSTANCE.instance_id}. 그 전엔 null
 * @param actionProgressId in_progress로 전환된 뒤 연결되는 진입 action의
 *                         {@code ACTION_PROGRESS.action_progress_id}. 그 전엔 null.
 *                         이슈 #50 — 승격한 턴이 지나도 이 업무가 계속 진행중임을
 *                         {@code TurnContext}에 다시 실어 보낼 수 있게 세션에 보관한다.
 */
public record TaskQueueItem(
        String queueItemId,
        String taskTypeId,
        QueueItemStatus status,
        Map<String, Object> slots,
        double confidence,
        Instant createdAt,
        int mentionOrder,
        String taskInstanceId,
        String actionProgressId
) {
}

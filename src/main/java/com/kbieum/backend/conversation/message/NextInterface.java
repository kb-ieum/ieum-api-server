package com.kbieum.backend.conversation.message;

import java.util.Map;

/**
 * {@code CONVERSATION_MESSAGE.next_interface} — assistant 메시지가 요구한 신호.
 * docs/backend/03-database.md 6절. JSONB로 저장된다.
 *
 * <p>★ 문서 원문은 {@code interface_id}지만 그 이름은 폐기됐다
 * (ieum-spec/shared/02-glossary-and-ids.md 6절 — {@code interface_id} → {@code action_id}). 여기서는
 * 현재 이름을 쓴다.
 *
 * @param actionId       요구한 게이트의 {@code ACTION_MASTER.action_id}
 * @param taskInstanceId 어느 업무 인스턴스인지
 * @param stepId         어느 {@code TASK_STEP}인지
 * @param params         신호별 부가 파라미터
 */
public record NextInterface(
        String actionId,
        String taskInstanceId,
        String stepId,
        Map<String, Object> params
) {
}

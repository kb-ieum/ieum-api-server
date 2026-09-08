package com.kbieum.backend.conversation.message;

import java.time.Instant;

/**
 * {@code CONVERSATION_MESSAGE.interface_outcome} — {@link NextInterface}가 요구한 신호가
 * 어떻게 끝났는지 사후 기록. docs/backend/03-database.md 6절. JSONB로 저장된다.
 *
 * <p>★ 문서 원문은 {@code last_call_id}지만 그 이름은 폐기됐다
 * (ieum-spec/shared/02-glossary-and-ids.md 6절 — {@code interface_outcome.last_call_id} →
 * {@code interface_outcome.last_action_progress_id}). 여기서는 현재 이름을 쓴다.
 *
 * @param result             success | fail
 * @param attemptCount       "여기서 세 번 틀리고 통과했다"를 재생하기 위한 시도 횟수
 * @param completedAt        신호가 끝난 시각
 * @param lastActionProgressId 마지막 시도의 {@code ACTION_PROGRESS.action_progress_id}
 */
public record InterfaceOutcome(
        InterfaceResult result,
        int attemptCount,
        Instant completedAt,
        String lastActionProgressId
) {
}

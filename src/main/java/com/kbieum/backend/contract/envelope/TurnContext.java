package com.kbieum.backend.contract.envelope;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.contract.value.ActionProgressId;

/**
 * 대화 응답의 {@code context} — <b>식별자 하나뿐이다.</b>
 *
 * <p>업무 진행 중일 때만 실린다. 서버가 이 값을
 * {@code TASK_STEP_PROGRESS.progress_id}로 매핑해 {@code TRANSACTION.idempotency_key}에
 * 쓰므로 <b>클라이언트는 단계 구조를 몰라도 된다.</b>
 *
 * <p>★ {@code voice_confirm} action이 발화로 그 자리에서 완료되면 응답에서 이 필드가
 * <b>빠진다</b> — 앱은 그것을 신호로 화면을 닫는다.
 */
public record TurnContext(@JsonProperty("action_progress_id") ActionProgressId actionProgressId) {
}

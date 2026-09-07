package com.kbieum.backend.contract.value;

/**
 * {@code TASK_STEP_PROGRESS.progress_id}.
 *
 * <p>★ <b>그대로 멱등성 키로 쓰인다</b> — {@code TRANSACTION.idempotency_key}에 UNIQUE 제약이
 * 걸리고, 예약 확정({@code POST /reservations})의 중복 요청도 이 값으로 막는다.
 *
 * <p>클라이언트는 이 값을 직접 보지 않는다. 와이어에는 {@link ActionProgressId}만 나가고
 * 서버가 매핑한다 — 클라이언트가 단계 구조를 알 이유가 없다.
 */
public record ProgressId(String value) {
}

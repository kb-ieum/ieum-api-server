package com.kbieum.backend.contract.value;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * {@code ACTION_PROGRESS.action_progress_id}.
 *
 * <p>★ <b>와이어에 나가는 유일한 진행 식별자다.</b> 대화 응답의
 * {@code context.action_progress_id}로 내려가고, 앱은 그것을 그대로 되돌려준다
 * ({@code /actions/{action_progress_id}/...}).
 *
 * <p>★ <b>클라이언트가 만들지 않는다.</b> 서버가 준 것을 되돌려주는 규칙이라야
 * 앱 재시작을 견딘다.
 */
public record ActionProgressId(String value) {

    /** 와이어에는 {@code {"value": "..."}}가 아니라 평문 문자열로 나간다. */
    @JsonValue
    public String value() {
        return value;
    }
}

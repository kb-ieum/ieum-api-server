package com.kbieum.backend.contract.action;

import com.kbieum.backend.contract.envelope.NextDirective;

import java.util.List;

/**
 * 핸들러가 돌려주는 것.
 *
 * <p>대화 응답 조립(공감 한마디 + 업무 문장)은 <b>허브가 한다</b> — 핸들러는 업무 문장과
 * 다음 신호만 만든다.
 */
public record ActionOutcome(

        Status status,

        /** 문장. <b>고정 템플릿에 값만 치환한 것</b>이지 LLM이 지어낸 것이 아니다. */
        String message,

        /** nullable — 다음 action/state. 업무가 끝났으면 null. */
        NextDirective next,

        /** 아직 못 채운 필드 키. 되물을 때·{@code FIELDS_INCOMPLETE}의 detail로 쓴다. */
        List<String> missingFields
) {

    public enum Status {
        /** 필수 필드가 덜 찼다 — 같은 action을 다시 내려보낸다. */
        AWAITING_INPUT,
        /** 필드는 다 찼고 게이트가 남았다 — 게이트 action을 내려보낸다. */
        AWAITING_GATE,
        /** 이 action이 끝났다 — 다음 단계 또는 state 또는 next:null. */
        COMPLETED,
        /**
         * 실패. {@code failure_mode='envelope'}면 대화 응답으로 나가고,
         * {@code 'sync_4xx'}면 핸들러가 아예 예외를 던져 동기 4xx로 즉답한다
         * (그 경우 이 값이 쓰이지 않는다).
         */
        FAILED
    }
}

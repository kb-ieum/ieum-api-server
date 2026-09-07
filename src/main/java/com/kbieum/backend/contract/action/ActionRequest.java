package com.kbieum.backend.contract.action;

import com.kbieum.backend.contract.value.ActionProgressId;

import java.util.Map;

/** {@link ActionHandler}에 들어가는 입력. */
public record ActionRequest(

        String userId,

        String sessionId,

        /** nullable — 첫 턴(ACTION_PROGRESS 생성 전)이면 null. */
        ActionProgressId actionProgressId,

        /** 지금까지 채워진 필드. ★ 키는 영문. {@code ACTION_PROGRESS.field_values}에서 온다. */
        Map<String, Object> fields,

        /**
         * {@code field_schema[].persist == false}인 필드(PIN·OTP).
         * ★ <b>저장하지 않는다</b> — 검증에만 쓰고 버린다.
         */
        Map<String, Object> transientFields
) {
}

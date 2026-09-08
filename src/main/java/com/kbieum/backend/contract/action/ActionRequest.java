package com.kbieum.backend.contract.action;

import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;

import java.util.Map;

/** {@link ActionHandler}에 들어가는 입력. */
public record ActionRequest(

        String userId,

        /** 인증 credential이 귀속된 요청 기기. */
        String deviceId,

        String sessionId,

        /** nullable — 첫 턴(ACTION_PROGRESS 생성 전)이면 null. */
        ActionProgressId actionProgressId,

        /** 이 action이 속한 업무 인스턴스. 로그인 같은 독립 action이면 nullable. */
        String taskInstanceId,

        /** 업무 단계 진행 ID이자 금융 실행 멱등성 키. 독립 action이면 nullable. */
        ProgressId progressId,

        /** 지금까지 채워진 필드. ★ 키는 영문. {@code ACTION_PROGRESS.field_values}에서 온다. */
        Map<String, Object> fields,

        /**
         * {@code field_schema[].persist == false}인 필드(PIN·OTP).
         * ★ <b>저장하지 않는다</b> — 검증에만 쓰고 버린다.
         */
        Map<String, Object> transientFields
) {
}

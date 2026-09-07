package com.kbieum.backend.auth.sms;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code POST /auth/sms/send} 요청 본문. {@code ieum-spec/shared/04-endpoints.md} 1-1절과 1:1.
 *
 * <p>★ Bean Validation({@code @Valid})을 쓰지 않는다 — {@code common/}의 전역
 * {@code @RestControllerAdvice}가 아직 없어(소유자 미지정) 검증 예외가 우리 에러 형식으로
 * 안 나간다. 형식 검증은 {@link SmsService}가 {@code ApiException(VALIDATION_ERROR)}로
 * 직접 던진다({@link com.kbieum.backend.conversation.turn.ActionController}와 같은
 * 임시 방편).
 */
public record SmsSendRequest(

        @JsonProperty("phone_number") String phoneNumber,

        OtpPurpose purpose
) {
}

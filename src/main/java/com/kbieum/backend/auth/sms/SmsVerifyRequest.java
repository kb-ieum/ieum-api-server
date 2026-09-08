package com.kbieum.backend.auth.sms;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code POST /auth/sms/verify} 요청 본문. {@code ieum-spec/shared/04-endpoints.md} 1-1절과 1:1.
 * {@link SmsSendRequest}처럼 Bean Validation을 쓰지 않는다 — 필드 검증은 {@link SmsService}가
 * 담당한다.
 */
public record SmsVerifyRequest(

        @JsonProperty("phone_number") String phoneNumber,

        String code,

        OtpPurpose purpose
) {
}

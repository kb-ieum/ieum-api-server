package com.kbieum.backend.auth.sms;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * {@code POST /auth/sms/send} 응답. {@code ieum-spec/shared/04-endpoints.md} 1-1절과 1:1.
 */
public record SmsSendResponse(

        @JsonProperty("sent_at") Instant sentAt,

        @JsonProperty("expires_in") long expiresIn,

        @JsonProperty("resend_after_sec") long resendAfterSec
) {

    static SmsSendResponse from(SmsService.SendResult result) {
        return new SmsSendResponse(result.sentAt(), result.expiresIn().toSeconds(), result.resendAfter().toSeconds());
    }
}

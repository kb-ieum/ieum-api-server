package com.kbieum.backend.auth.sms;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code POST /auth/sms/verify} 응답. {@code ieum-spec/shared/04-endpoints.md} 1-1절과 1:1.
 */
public record SmsVerifyResponse(

        String ticket,

        @JsonProperty("expires_in") long expiresIn,

        @JsonProperty("account_exists") boolean accountExists
) {

    static SmsVerifyResponse from(SmsService.VerifyResult result) {
        return new SmsVerifyResponse(result.ticket(), result.expiresIn().toSeconds(), result.accountExists());
    }
}

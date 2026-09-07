package com.kbieum.backend.auth.sms;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code ieum-spec/shared/04-endpoints.md} 1-1절 — {@code purpose}는 {@code signup|login|account_link}
 * 셋뿐이다. 같은 전화번호라도 목적이 다르면 별개의 인증번호·ticket으로 취급한다.
 */
public enum OtpPurpose {

    @JsonProperty("signup") SIGNUP,
    @JsonProperty("login") LOGIN,
    @JsonProperty("account_link") ACCOUNT_LINK
}

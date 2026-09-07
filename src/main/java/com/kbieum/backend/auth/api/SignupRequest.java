package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SignupRequest(
        String ticket,
        String name,
        @JsonProperty("home_address") String homeAddress
) {
}

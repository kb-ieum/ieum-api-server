package com.kbieum.backend.auth.api;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TokenRefreshRequest(@JsonProperty("refresh_token") String refreshToken) {
}

package com.kbieum.backend.auth.api;

public record BiometricLoginRequest(String challenge, String signature) {}

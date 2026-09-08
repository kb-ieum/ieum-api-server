package com.kbieum.backend.finance.adapter;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.finance.mock")
public record MockTransferProperties(FailureMode failureMode) {
    public MockTransferProperties {
        failureMode = failureMode == null ? FailureMode.none : failureMode;
    }

    public enum FailureMode {
        none, insufficient_balance, limit_exceeded, timeout, unknown_account
    }
}

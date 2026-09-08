package com.kbieum.backend.finance.transfer;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.transfer")
public record TransferProperties(
        BigDecimal perTransactionLimit,
        BigDecimal dailyLimit,
        Duration executeTimeout,
        Duration unknownRecheckDelay,
        Duration nameInquiryTimeout
) {}

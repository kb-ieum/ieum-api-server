package com.kbieum.backend.finance.inquiry;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.finance.inquiry")
public record FinanceInquiryProperties(int defaultLookbackDays) {
}

package com.kbieum.backend.finance.inquiry;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FinanceInquiryProperties.class)
class FinanceInquiryConfiguration {
}

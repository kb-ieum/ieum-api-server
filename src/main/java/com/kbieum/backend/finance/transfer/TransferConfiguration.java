package com.kbieum.backend.finance.transfer;

import com.kbieum.backend.finance.adapter.MockTransferProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({TransferProperties.class, MockTransferProperties.class})
class TransferConfiguration {}

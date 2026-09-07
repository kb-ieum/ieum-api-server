package com.kbieum.backend.auth.sms;

import net.nurigo.sdk.NurigoApp;
import net.nurigo.sdk.message.service.DefaultMessageService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SOLAPI(nurigo SDK) 클라이언트 + {@code app.sms.*}/{@code app.auth.ticket-ttl} 바인딩.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({SmsProperties.class, TicketProperties.class})
class SmsConfiguration {

    private static final String SOLAPI_DOMAIN = "https://api.solapi.com";

    @Bean
    DefaultMessageService solapiMessageService(SmsProperties properties) {
        return NurigoApp.INSTANCE.initialize(properties.apiKey(), properties.apiSecret(), SOLAPI_DOMAIN);
    }
}

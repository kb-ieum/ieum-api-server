package com.kbieum.backend.conversation.session;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * {@link SessionStore}가 시간을 직접 {@link Instant#now()}로 읽지 않고 {@link Clock}으로
 * 받게 해 TTL 만료를 테스트에서 결정적으로 재현할 수 있게 한다.
 */
@Configuration
class SessionClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}

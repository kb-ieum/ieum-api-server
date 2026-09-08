package com.kbieum.backend.auth.sms;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.auth.ticket-ttl} — ieum-spec/shared/07-constants.md 7절. SMS 검증 성공 후 발급하는
 * {@code ticket}의 수명(300초)만 받는다. {@code app.auth.*}의 나머지 키(access/refresh
 * token TTL 등)는 로그인 세션 이슈에서 별도로 바인딩한다 — 같은 prefix에 여러
 * {@code @ConfigurationProperties} 빈을 두는 것은 각자 필요한 필드만 읽는 정상적인 방식이다.
 */
@ConfigurationProperties("app.auth")
public record TicketProperties(Duration ticketTtl) {
}

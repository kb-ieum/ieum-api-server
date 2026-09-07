package com.kbieum.backend.auth.session;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 로그인 토큰 수명과 JWT 서명 비밀값. */
@ConfigurationProperties("app.auth")
public record AuthSessionProperties(
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        String jwtSecret
) {
}

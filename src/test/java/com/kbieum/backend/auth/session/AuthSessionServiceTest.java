package com.kbieum.backend.auth.session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuthSessionServiceTest {

    @Test
    void 원문_토큰은_반환하고_DB에는_해시만_저장한다() throws Exception {
        AuthSessionRepository repository = mock(AuthSessionRepository.class);
        AuthSessionProperties properties = new AuthSessionProperties(
                Duration.ofMinutes(30), Duration.ofDays(14),
                "test-jwt-secret-that-is-at-least-32-bytes-long");
        Instant now = Instant.parse("2026-09-08T00:00:00Z");
        AuthSessionService service = new AuthSessionService(repository, properties,
                Clock.fixed(now, ZoneOffset.UTC));

        AuthSessionService.IssuedSession issued = service.issue("us_1", "dev_1");

        ArgumentCaptor<AuthSession> stored = ArgumentCaptor.forClass(AuthSession.class);
        verify(repository).save(stored.capture());
        assertThat(issued.accessToken()).contains(".");
        assertThat(issued.refreshToken()).isNotBlank();
        assertThat(stored.getValue().getAccessTokenHash()).isEqualTo(hash(issued.accessToken()));
        assertThat(stored.getValue().getRefreshTokenHash()).isEqualTo(hash(issued.refreshToken()));
        assertThat(stored.getValue().getAccessTokenHash()).isNotEqualTo(issued.accessToken());
        assertThat(stored.getValue().getExpiresAt()).isEqualTo(now.plus(Duration.ofDays(14)));
    }

    private static String hash(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}

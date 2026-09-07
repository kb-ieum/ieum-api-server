package com.kbieum.backend.auth.session;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

    @Test
    void 유효한_JWT와_세션과_기기가_모두_일치하면_인증한다() {
        SessionFixture fixture = newFixture();

        AuthenticatedUser principal = fixture.service().authenticate(
                fixture.issued().accessToken(), "dev_1");

        assertThat(principal.userId()).isEqualTo("us_1");
        assertThat(principal.deviceId()).isEqualTo("dev_1");
        assertThat(principal.getName()).isEqualTo("us_1");
    }

    @Test
    void 요청_기기가_JWT와_다르면_DEVICE_NOT_REGISTERED다() {
        SessionFixture fixture = newFixture();

        assertError(() -> fixture.service().authenticate(fixture.issued().accessToken(), "dev_2"),
                ErrorCode.DEVICE_NOT_REGISTERED);
    }

    @Test
    void 폐기된_세션은_SESSION_EXPIRED다() {
        SessionFixture fixture = newFixture();
        fixture.session().revoke(fixture.clock().instant());

        assertError(() -> fixture.service().authenticate(fixture.issued().accessToken(), "dev_1"),
                ErrorCode.SESSION_EXPIRED);
    }

    @Test
    void 만료된_Access_Token은_TOKEN_EXPIRED다() {
        SessionFixture fixture = newFixture();
        fixture.clock().advance(Duration.ofMinutes(31));

        assertError(() -> fixture.service().authenticate(fixture.issued().accessToken(), "dev_1"),
                ErrorCode.TOKEN_EXPIRED);
    }

    @Test
    void 변조된_Access_Token은_SESSION_EXPIRED다() {
        SessionFixture fixture = newFixture();
        String token = fixture.issued().accessToken();
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertError(() -> fixture.service().authenticate(tampered, "dev_1"),
                ErrorCode.SESSION_EXPIRED);
    }

    private SessionFixture newFixture() {
        AuthSessionRepository repository = mock(AuthSessionRepository.class);
        AuthSessionProperties properties = new AuthSessionProperties(
                Duration.ofMinutes(30), Duration.ofDays(14),
                "test-jwt-secret-that-is-at-least-32-bytes-long");
        MutableClock clock = new MutableClock(Instant.parse("2026-09-08T00:00:00Z"));
        AuthSessionService service = new AuthSessionService(repository, properties, clock);
        AuthSessionService.IssuedSession issued = service.issue("us_1", "dev_1");
        ArgumentCaptor<AuthSession> captor = ArgumentCaptor.forClass(AuthSession.class);
        verify(repository).save(captor.capture());
        AuthSession session = captor.getValue();
        when(repository.findById(session.getSessionId())).thenReturn(Optional.of(session));
        return new SessionFixture(service, issued, session, clock);
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable action,
                                    ErrorCode expected) {
        assertThatThrownBy(action)
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(expected));
    }

    private static String hash(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private record SessionFixture(AuthSessionService service, AuthSessionService.IssuedSession issued,
                                  AuthSession session, MutableClock clock) {
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant current) {
            this.current = new AtomicReference<>(current);
        }

        void advance(Duration duration) {
            current.updateAndGet(value -> value.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}

package com.kbieum.backend.auth.session;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionLifecycleServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private static final AuthSessionProperties PROPERTIES = new AuthSessionProperties(
            Duration.ofMinutes(30), Duration.ofDays(14), "test-secret-at-least-32-bytes-long");
    private final AuthSessionRepository repository = mock(AuthSessionRepository.class);
    private final AuthSessionService service = new AuthSessionService(repository, PROPERTIES,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void refresh는_기존_세션을_폐기하고_새_토큰을_발급한다() {
        AuthSessionService.IssuedSession original = service.issue("us_1", "dev_1");
        ArgumentCaptor<AuthSession> saved = ArgumentCaptor.forClass(AuthSession.class);
        verify(repository).save(saved.capture());
        AuthSession oldSession = saved.getValue();
        when(repository.findByRefreshTokenHash(sha256(original.refreshToken())))
                .thenReturn(Optional.of(oldSession));

        AuthSessionService.IssuedSession rotated = service.refresh(original.refreshToken());

        assertThat(oldSession.getRevokedAt()).isEqualTo(NOW);
        assertThat(rotated.accessToken()).isNotEqualTo(original.accessToken());
        assertThat(rotated.refreshToken()).isNotEqualTo(original.refreshToken());
        verify(repository, times(2)).save(any(AuthSession.class));
    }

    @Test
    void 폐기되거나_만료된_refresh_token은_재사용할_수_없다() {
        AuthSession revoked = session("refresh");
        revoked.revoke(NOW.minusSeconds(1));
        when(repository.findByRefreshTokenHash(sha256("refresh"))).thenReturn(Optional.of(revoked));
        assertSessionExpired(() -> service.refresh("refresh"));

        AuthSession expired = new AuthSession("as_2", "us_1", "dev_1", "access", sha256("expired"),
                NOW.minus(Duration.ofDays(14)), NOW);
        when(repository.findByRefreshTokenHash(sha256("expired"))).thenReturn(Optional.of(expired));
        assertSessionExpired(() -> service.refresh("expired"));
        verify(repository, never()).save(any());
    }

    @Test
    void 로그아웃은_검증된_access_token의_세션을_폐기한다() {
        AuthSessionService.IssuedSession issued = service.issue("us_1", "dev_1");
        ArgumentCaptor<AuthSession> saved = ArgumentCaptor.forClass(AuthSession.class);
        verify(repository).save(saved.capture());
        AuthSession session = saved.getValue();
        when(repository.findById(session.getSessionId())).thenReturn(Optional.of(session));
        when(repository.findByAccessTokenHash(sha256(issued.accessToken()))).thenReturn(Optional.of(session));

        service.logout(issued.accessToken(), "dev_1");

        assertThat(session.getRevokedAt()).isEqualTo(NOW);
        assertSessionExpired(() -> service.authenticate(issued.accessToken(), "dev_1"));
    }

    @Test
    void 존재하지_않는_refresh_token과_다른_기기의_로그아웃을_거부한다() {
        assertSessionExpired(() -> service.refresh("unknown"));
        AuthSessionService.IssuedSession issued = service.issue("us_1", "dev_1");
        assertThatThrownBy(() -> service.logout(issued.accessToken(), "dev_other"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code())
                        .isEqualTo(ErrorCode.DEVICE_NOT_REGISTERED));
    }

    private static AuthSession session(String refreshToken) {
        return new AuthSession("as_1", "us_1", "dev_1", "access", sha256(refreshToken),
                NOW, NOW.plus(Duration.ofDays(14)));
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void assertSessionExpired(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable).isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.SESSION_EXPIRED));
    }
}

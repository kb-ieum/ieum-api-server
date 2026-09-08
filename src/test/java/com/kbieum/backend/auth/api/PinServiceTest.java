package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountLinkedPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PinServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final AuthCredentialRepository credentials = mock(AuthCredentialRepository.class);
    private final DeviceRepository devices = mock(DeviceRepository.class);
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final AccountLinkedPort accountLinked = mock(AccountLinkedPort.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PinService service = new PinService(credentials, devices, sessions, accountLinked, encoder,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void 유효한_세션의_사용자와_기기에_PIN_해시를_등록한다() {
        when(sessions.authenticate("access", "dev_1")).thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(credentials.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        AuthCredential result = service.register("Bearer access", "dev_1", new PinRequest("1234"));
        assertThat(result.getCredentialId()).startsWith("cr_");
        assertThat(result.getUserId()).isEqualTo("us_1");
        assertThat(result.getCredentialType()).isEqualTo(CredentialType.PIN);
        assertThat(result.getCredentialKey()).isNotEqualTo("1234");
        assertThat(encoder.matches("1234", result.getCredentialKey())).isTrue();
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getLastUsedAt()).isNull();
    }

    @Test
    void PIN_로그인에_성공하면_사용시각을_기록하고_세션을_발급한다() {
        Device device = new Device("dev_1", "us_1", NOW.minusSeconds(60));
        AuthCredential credential = AuthCredential.pin("cr_1", "us_1", "dev_1",
                encoder.encode("1234"), NOW.minusSeconds(30));
        when(devices.findById("dev_1")).thenReturn(Optional.of(device));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(credential));
        var issued = new AuthSessionService.IssuedSession("access", "refresh", Duration.ofMinutes(30));
        when(sessions.issue("us_1", "dev_1")).thenReturn(issued);
        when(accountLinked.isLinked("us_1")).thenReturn(true);
        assertThat(service.login("dev_1", new PinRequest("1234")))
                .isEqualTo(new LoginResult(issued, true));
        assertThat(credential.getLastUsedAt()).isEqualTo(NOW);
    }

    @Test
    void 잘못된_PIN은_횟수를_세거나_credential을_변경하지_않는다() {
        Device device = new Device("dev_1", "us_1", NOW);
        AuthCredential credential = AuthCredential.pin("cr_1", "us_1", "dev_1", encoder.encode("1234"), NOW);
        when(devices.findById("dev_1")).thenReturn(Optional.of(device));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(credential));
        assertFailure(() -> service.login("dev_1", new PinRequest("9999")), ErrorCode.AUTH_FAILED);
        assertThat(credential.getLastUsedAt()).isNull();
        verifyNoMoreInteractions(sessions);
    }

    @Test
    void 미등록_기기와_PIN은_구분된_인증_오류다() {
        assertFailure(() -> service.login("dev_unknown", new PinRequest("1234")), ErrorCode.DEVICE_NOT_REGISTERED);
        when(devices.findById("dev_1")).thenReturn(Optional.of(new Device("dev_1", "us_1", NOW)));
        assertFailure(() -> service.login("dev_1", new PinRequest("1234")), ErrorCode.AUTH_FAILED);
    }

    @Test
    void 숫자_네자리가_아니면_저장소를_조회하지_않는다() {
        for (String pin : new String[]{null, "123", "12345", "12a4", "１２３４"}) {
            assertFailure(() -> service.login("dev_1", new PinRequest(pin)), ErrorCode.VALIDATION_ERROR);
        }
        verifyNoInteractions(devices, credentials, sessions);
    }

    @Test
    void 등록은_Bearer_토큰을_요구하고_중복_PIN을_거부한다() {
        assertFailure(() -> service.register(null, "dev_1", new PinRequest("1234")), ErrorCode.SESSION_EXPIRED);
        when(sessions.authenticate("access", "dev_1")).thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(credentials.findByDeviceIdAndCredentialType("dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(AuthCredential.pin("cr_1", "us_1", "dev_1", "hash", NOW)));
        assertFailure(() -> service.register("Bearer access", "dev_1", new PinRequest("1234")),
                ErrorCode.VALIDATION_ERROR);
        verify(credentials, never()).save(any());
    }

    private static void assertFailure(ThrowingCallable callable, ErrorCode code) {
        assertThatThrownBy(callable).isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(code));
    }
}

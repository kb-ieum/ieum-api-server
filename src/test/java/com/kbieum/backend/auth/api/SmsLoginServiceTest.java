package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountLinkedPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmsLoginServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final TicketStore tickets = mock(TicketStore.class);
    private final UserRepository users = mock(UserRepository.class);
    private final DeviceRepository devices = mock(DeviceRepository.class);
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final AccountLinkedPort accountLinked = mock(AccountLinkedPort.class);
    private final SmsLoginService service = new SmsLoginService(tickets, users, devices, sessions, accountLinked,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private void loginTicket() {
        when(tickets.consume("tk_login")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.LOGIN, NOW.plusSeconds(300))));
        when(users.findByPhoneNumber("01011110001")).thenReturn(Optional.of(
                new User("us_1", "01011110001", "홍길동", NOW, null)));
    }

    @Test
    void ticket의_사용자로_새_기기를_등록하고_공통_세션을_발급한다() {
        loginTicket();
        var issued = new AuthSessionService.IssuedSession("access", "refresh", Duration.ofMinutes(30));
        when(sessions.issue("us_1", "dev_new")).thenReturn(issued);
        when(accountLinked.isLinked("us_1")).thenReturn(true);
        assertThat(service.login(" dev_new ", new SmsLoginRequest("tk_login")))
                .isEqualTo(new LoginResult(issued, true));
        var device = ArgumentCaptor.forClass(Device.class);
        verify(devices).save(device.capture());
        assertThat(device.getValue().getDeviceId()).isEqualTo("dev_new");
        assertThat(device.getValue().getUserId()).isEqualTo("us_1");
        assertThat(device.getValue().getRegisteredAt()).isEqualTo(NOW);
        assertThat(device.getValue().getLastSensitiveAuthAt()).isNull();
        verify(users, never()).save(any());
    }

    @Test
    void 같은_사용자의_기기는_인증_기록을_덮어쓰지_않는다() {
        loginTicket();
        Device device = new Device("dev_1", "us_1", NOW.minusSeconds(100));
        device.recordSensitiveAuthentication(NOW.minusSeconds(10));
        when(devices.findById("dev_1")).thenReturn(Optional.of(device));
        service.login("dev_1", new SmsLoginRequest("tk_login"));
        verify(devices, never()).save(any());
        verify(sessions).issue("us_1", "dev_1");
        assertThat(device.getLastSensitiveAuthAt()).isEqualTo(NOW.minusSeconds(10));
    }

    @Test
    void 다른_사용자의_기기를_탈취하지_않는다() {
        loginTicket();
        when(devices.findById("dev_1")).thenReturn(Optional.of(new Device("dev_1", "us_other", NOW)));
        assertFailure("dev_1", new SmsLoginRequest("tk_login"), ErrorCode.DEVICE_NOT_REGISTERED);
        verify(devices, never()).save(any());
        verifyNoInteractions(sessions);
    }

    @Test
    void 미가입_번호로는_사용자를_만들지_않는다() {
        loginTicket();
        when(users.findByPhoneNumber("01011110001")).thenReturn(Optional.empty());
        assertFailure("dev_1", new SmsLoginRequest("tk_login"), ErrorCode.AUTH_FAILED);
        verify(users, never()).save(any());
        verifyNoInteractions(devices, sessions);
    }

    @Test
    void 다른_목적은_로그인에_사용하지_못한다() {
        when(tickets.consume("tk_signup")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.SIGNUP, NOW.plusSeconds(300))));
        assertFailure("dev_1", new SmsLoginRequest("tk_signup"), ErrorCode.AUTH_FAILED);
        verifyNoInteractions(users, devices, sessions);
    }

    @Test
    void 없거나_만료되거나_소비된_ticket은_거부한다() {
        assertFailure("dev_1", new SmsLoginRequest("tk_missing"), ErrorCode.AUTH_FAILED);
        verifyNoInteractions(users, devices, sessions);
    }

    @Test
    void 필수값을_검증한_뒤_ticket을_소비한다() {
        assertFailure(null, new SmsLoginRequest("tk_login"), ErrorCode.VALIDATION_ERROR);
        assertFailure(" ", new SmsLoginRequest("tk_login"), ErrorCode.VALIDATION_ERROR);
        assertFailure("dev_1", null, ErrorCode.VALIDATION_ERROR);
        assertFailure("dev_1", new SmsLoginRequest(" "), ErrorCode.VALIDATION_ERROR);
        verifyNoInteractions(tickets, users, devices, sessions);
    }

    private void assertFailure(String deviceId, SmsLoginRequest request, ErrorCode code) {
        assertThatThrownBy(() -> service.login(deviceId, request)).isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(code));
    }
}

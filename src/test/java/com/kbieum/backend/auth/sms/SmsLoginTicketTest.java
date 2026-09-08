package com.kbieum.backend.auth.sms;

import com.kbieum.backend.auth.api.SmsLoginRequest;
import com.kbieum.backend.auth.api.SmsLoginService;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.port.AccountLinkedPort;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmsLoginTicketTest {
    @Test
    void 실제_ticket은_로그인_한번만_허용하고_만료_시각부터_거부한다() {
        Instant now = Instant.parse("2026-09-08T00:00:00Z");
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(now);
        TicketStore tickets = new TicketStore(new TicketProperties(Duration.ofSeconds(300)), clock);
        UserRepository users = mock(UserRepository.class);
        AuthSessionService sessions = mock(AuthSessionService.class);
        when(users.findByPhoneNumber("01011110001")).thenReturn(Optional.of(
                new User("us_1", "01011110001", "홍길동", now, null)));
        SmsLoginService service = new SmsLoginService(tickets, users, mock(DeviceRepository.class), sessions,
                mock(AccountLinkedPort.class), clock);
        String ticket = tickets.issue("01011110001", OtpPurpose.LOGIN);
        service.login("dev_1", new SmsLoginRequest(ticket));
        assertThatThrownBy(() -> service.login("dev_1", new SmsLoginRequest(ticket)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));

        String expired = tickets.issue("01011110001", OtpPurpose.LOGIN);
        when(clock.instant()).thenReturn(now.plusSeconds(300));
        assertThatThrownBy(() -> service.login("dev_1", new SmsLoginRequest(expired)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
        verify(sessions, times(1)).issue("us_1", "dev_1");
    }
}

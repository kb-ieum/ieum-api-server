package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.Address;
import com.kbieum.backend.auth.user.AddressRepository;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.auth.user.MockGeoLocation;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SignupServiceTest {

    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private static final MockGeoLocation MOCK_GEO_LOCATION = new MockGeoLocation(36.9055133, 129.3727583);

    @Test
    void signupTicket으로_주소_사용자_기기_세션을_연결한다() {
        TicketStore tickets = mock(TicketStore.class);
        UserRepository users = mock(UserRepository.class);
        AddressRepository addresses = mock(AddressRepository.class);
        DeviceRepository devices = mock(DeviceRepository.class);
        AuthSessionService sessions = mock(AuthSessionService.class);
        when(tickets.consume("tk_signup")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.SIGNUP, NOW.plusSeconds(300))));
        when(users.findByPhoneNumber("01011110001")).thenReturn(Optional.empty());
        when(sessions.issue(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.eq("dev_1")))
                .thenReturn(new AuthSessionService.IssuedSession("access", "refresh", Duration.ofMinutes(30)));
        SignupService service = new SignupService(tickets, users, addresses, devices, sessions,
                Clock.fixed(NOW, ZoneOffset.UTC), MOCK_GEO_LOCATION);

        SignupService.SignupResult result = service.signup("dev_1",
                new SignupRequest("tk_signup", " 홍길동 ", " 경상북도 울진군 울진읍 "));

        ArgumentCaptor<Address> address = ArgumentCaptor.forClass(Address.class);
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(addresses).save(address.capture());
        verify(users).save(user.capture());
        assertThat(address.getValue().getAddressText()).isEqualTo("경상북도 울진군 울진읍");
        assertThat(address.getValue().getLat()).isEqualTo(36.9055133);
        assertThat(address.getValue().getLng()).isEqualTo(129.3727583);
        assertThat(user.getValue().getName()).isEqualTo("홍길동");
        assertThat(user.getValue().getPhoneNumber()).isEqualTo("01011110001");
        assertThat(user.getValue().getHomeAddressId()).isEqualTo(address.getValue().getAddressId());
        assertThat(result.session().accessToken()).isEqualTo("access");
    }

    @Test
    void 다른_목적의_ticket은_회원가입에_쓸_수_없다() {
        TicketStore tickets = mock(TicketStore.class);
        when(tickets.consume("tk_login")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.LOGIN, NOW.plusSeconds(300))));
        SignupService service = new SignupService(tickets, mock(UserRepository.class),
                mock(AddressRepository.class), mock(DeviceRepository.class), mock(AuthSessionService.class),
                Clock.fixed(NOW, ZoneOffset.UTC), MOCK_GEO_LOCATION);

        assertThatThrownBy(() -> service.signup("dev_1",
                new SignupRequest("tk_login", "홍길동", "울진군")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 이름과_집주소는_필수다() {
        SignupService service = new SignupService(mock(TicketStore.class), mock(UserRepository.class),
                mock(AddressRepository.class), mock(DeviceRepository.class), mock(AuthSessionService.class),
                Clock.fixed(NOW, ZoneOffset.UTC), MOCK_GEO_LOCATION);

        assertThatThrownBy(() -> service.signup("dev_1", new SignupRequest("tk", " ", null)))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }
}

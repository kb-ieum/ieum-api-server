package com.kbieum.backend.auth.gate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AccountAccessAuthAdapterTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final TicketStore tickets = mock(TicketStore.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AccountAccessAuthAdapter adapter = new AccountAccessAuthAdapter(sessions, tickets, users);

    @Test
    void 세션인증_결과에서_사용자ID를_반환한다() {
        when(sessions.authenticate("access", "dev_1"))
                .thenReturn(new AuthenticatedUser("us_1", "dev_1"));

        assertThat(adapter.authenticate("access", "dev_1")).isEqualTo("us_1");
    }

    @Test
    void 계좌연동_ticket의_전화번호와_로그인사용자를_대조한다() {
        when(tickets.consume("tk_1")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.ACCOUNT_LINK, NOW.plusSeconds(300))));
        when(users.findByPhoneNumber("01011110001"))
                .thenReturn(Optional.of(new User("us_1", "01011110001", "박정순", NOW, null)));

        adapter.verifyAccountLinkTicket("tk_1", "us_1");
    }

    @Test
    void 다른_목적의_ticket은_거부한다() {
        when(tickets.consume("tk_1")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.SIGNUP, NOW.plusSeconds(300))));

        assertThatThrownBy(() -> adapter.verifyAccountLinkTicket("tk_1", "us_1"))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void ticket사용자와_로그인사용자가_다르면_거부한다() {
        when(tickets.consume("tk_1")).thenReturn(Optional.of(
                new TicketStore.Entry("01011110001", OtpPurpose.ACCOUNT_LINK, NOW.plusSeconds(300))));
        when(users.findByPhoneNumber("01011110001"))
                .thenReturn(Optional.of(new User("us_other", "01011110001", "다른 사용자", NOW, null)));

        assertThatThrownBy(() -> adapter.verifyAccountLinkTicket("tk_1", "us_1"))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }
}

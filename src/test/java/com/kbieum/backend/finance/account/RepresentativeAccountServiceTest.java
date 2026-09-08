package com.kbieum.backend.finance.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.RepresentativeAccountPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RepresentativeAccountServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final RepresentativeAccountPort representatives = mock(RepresentativeAccountPort.class);
    private final AccountAccessAuthPort auth = mock(AccountAccessAuthPort.class);
    private final RepresentativeAccountService service = new RepresentativeAccountService(
            accounts, representatives, auth, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void 사용자계좌_중_선택한_하나만_대표계좌로_변경한다() {
        Account old = account("ac_old", true);
        Account selected = account("ac_new", false);
        when(auth.authenticate("access", "dev_1")).thenReturn("us_1");
        when(accounts.findByAccountIdAndUserId("ac_new", "us_1")).thenReturn(Optional.of(selected));
        when(accounts.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(old, selected));

        Account changed = service.change("Bearer access", "dev_1",
                new RepresentativeAccountRequest("ac_new"));

        assertThat(changed.isRepresentative()).isTrue();
        assertThat(old.isRepresentative()).isFalse();
        verify(representatives).setRepresentativeAccount("us_1", "ac_new");
    }

    @Test
    void 다른사용자계좌는_NOT_FOUND다() {
        when(accounts.findByAccountIdAndUserId("ac_other", "us_1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.change("us_1", "ac_other"))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    private static Account account(String id, boolean representative) {
        return new Account(id, "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("100000"), representative, NOW, NOW);
    }
}

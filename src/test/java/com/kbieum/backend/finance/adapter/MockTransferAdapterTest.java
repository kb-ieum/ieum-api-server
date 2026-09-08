package com.kbieum.backend.finance.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MockTransferAdapterTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final AccountRepository accounts = mock(AccountRepository.class);

    @Test
    void 정상송금은_목계좌잔액을_차감한다() {
        Account account = new Account("ac_1", "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("320000"), true, NOW, NOW);
        when(accounts.findById("ac_1")).thenReturn(Optional.of(account));
        MockTransferAdapter adapter = adapter(MockTransferProperties.FailureMode.none);

        TransferPort.TransferResult result = adapter.transfer(command("50000"));

        assertThat(result.status()).isEqualTo(TransferPort.TransferResult.Status.SUCCESS);
        assertThat(result.balanceAfter()).isEqualByComparingTo("270000");
        assertThat(account.getBalance()).isEqualByComparingTo("270000");
    }

    @Test
    void 타임아웃_주입은_unknown을_반환한다() {
        TransferPort.TransferResult result = adapter(MockTransferProperties.FailureMode.timeout)
                .transfer(command("50000"));

        assertThat(result.status()).isEqualTo(TransferPort.TransferResult.Status.UNKNOWN);
    }

    @Test
    void 타임아웃후_결과조회는_기존요청을_확정하고_송금을_새로_요청하지_않는다() {
        Account account = new Account("ac_1", "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("320000"), true, NOW, NOW);
        when(accounts.findById("ac_1")).thenReturn(Optional.of(account));
        MockTransferAdapter adapter = adapter(MockTransferProperties.FailureMode.timeout);

        assertThat(adapter.transfer(command("50000")).status())
                .isEqualTo(TransferPort.TransferResult.Status.UNKNOWN);
        TransferPort.TransferResult resolved = adapter.findResult(new ProgressId("pg_1"), null);

        assertThat(resolved.status()).isEqualTo(TransferPort.TransferResult.Status.SUCCESS);
        assertThat(account.getBalance()).isEqualByComparingTo("270000");
        assertThat(adapter.findResult(new ProgressId("pg_1"), null).status())
                .isEqualTo(TransferPort.TransferResult.Status.UNKNOWN);
    }

    @Test
    void 없는계좌_주입은_실명조회와_송금을_실패시킨다() {
        MockTransferAdapter adapter = adapter(MockTransferProperties.FailureMode.unknown_account);

        assertThat(adapter.resolveRecipient("004", "123456789012")).isEmpty();
        assertThat(adapter.transfer(command("50000")).failureReason())
                .isEqualTo(TransferPort.TransferResult.FailureReason.INVALID_RECIPIENT);
    }

    private MockTransferAdapter adapter(MockTransferProperties.FailureMode mode) {
        return new MockTransferAdapter(accounts, new MockTransferProperties(mode),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static TransferPort.TransferCommand command(String amount) {
        return new TransferPort.TransferCommand(new ProgressId("pg_1"), "ac_1", "국민은행",
                "123456789012", new BigDecimal(amount), "홍○○", null);
    }
}

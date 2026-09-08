package com.kbieum.backend.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountConsentRepository;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.finance.transfer.FinancialTransactionRepository;
import com.kbieum.backend.finance.transfer.TransferProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BillPaymentPreparationServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-09T00:00:00Z");
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountConsentRepository consents = mock(AccountConsentRepository.class);
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final BillPaymentPreparationService service = new BillPaymentPreparationService(
            accounts, consents, transactions,
            new TransferProperties(new BigDecimal("1000000"), new BigDecimal("3000000"),
                    Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(5)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    private final Account account = new Account("ac_1", "us_1", null, "국민은행", "masked", "입출금",
            new BigDecimal("320000"), true, NOW, NOW);

    @BeforeEach
    void setUp() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(account));
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc("us_1", ConsentType.transfer))
                .thenReturn(Optional.of(new AccountConsent("co_1", "us_1", ConsentType.transfer,
                        NOW.minusSeconds(60), NOW.plusSeconds(3600), ConsentStatus.active)));
        when(transactions.sumCompletedTransferAmount(any(), any(), any())).thenReturn(BigDecimal.ZERO);
    }

    @Test
    void 사용자계좌와_동의_잔액_한도를_통과하면_납부를_준비한다() {
        var result = service.prepare(command("전기요금", "50000"));

        assertThat(result.status()).isEqualTo(BillPaymentPreparationService.PreparationResult.Status.READY);
        assertThat(result.payment().payee()).isEqualTo("전기요금");
        assertThat(result.payment().amount()).isEqualByComparingTo("50000");
        assertThat(result.currentBalance()).isEqualByComparingTo("320000");
    }

    @Test
    void 다른사용자_계좌는_사용할수없다() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.empty());

        var result = service.prepare(command("전기요금", "50000"));

        assertThat(result.failureReason()).isEqualTo(BillPaymentPreparationService.FailureReason.ACCOUNT_NOT_FOUND);
    }

    @Test
    void 출금동의가_없으면_인증전에_거부한다() {
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc("us_1", ConsentType.transfer))
                .thenReturn(Optional.empty());

        var result = service.prepare(command("전기요금", "50000"));

        assertThat(result.failureReason()).isEqualTo(BillPaymentPreparationService.FailureReason.CONSENT_REQUIRED);
    }

    @Test
    void 잔액부족과_한도초과를_인증전에_거부한다() {
        var insufficient = service.prepare(command("전기요금", "500000"));
        var overLimit = service.prepare(command("전기요금", "1000001"));

        assertThat(insufficient.failureReason())
                .isEqualTo(BillPaymentPreparationService.FailureReason.INSUFFICIENT_BALANCE);
        assertThat(overLimit.failureReason())
                .isEqualTo(BillPaymentPreparationService.FailureReason.INSUFFICIENT_BALANCE);

        Account richAccount = new Account("ac_1", "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("5000000"), true, NOW, NOW);
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(richAccount));
        assertThat(service.prepare(command("전기요금", "1000001")).failureReason())
                .isEqualTo(BillPaymentPreparationService.FailureReason.LIMIT_EXCEEDED);
    }

    private static BillPaymentPreparationService.PreparationCommand command(String payee, String amount) {
        return new BillPaymentPreparationService.PreparationCommand(
                "us_1", "ac_1", payee, new BigDecimal(amount));
    }
}

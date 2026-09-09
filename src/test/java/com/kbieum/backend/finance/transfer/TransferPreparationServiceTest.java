package com.kbieum.backend.finance.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountConsentRepository;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.finance.adapter.TransferPort;
import com.kbieum.backend.finance.preference.FavoriteRecipient;
import com.kbieum.backend.finance.preference.FavoriteRecipientRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransferPreparationServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountConsentRepository consents = mock(AccountConsentRepository.class);
    private final FavoriteRecipientRepository favorites = mock(FavoriteRecipientRepository.class);
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final TransferPort transferPort = mock(TransferPort.class);
    private final TransferPreparationService service = new TransferPreparationService(
            accounts, consents, favorites, transactions, transferPort,
            new TransferProperties(new BigDecimal("1000000"), new BigDecimal("3000000"),
                    Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(5)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    private final Account account = new Account("ac_1", "us_1", "co_1", "국민은행",
            "1234-**-****56", "입출금", new BigDecimal("320000"), true, NOW, NOW);

    @BeforeEach
    void setUp() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(account));
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(
                "us_1", ConsentType.transfer)).thenReturn(Optional.of(new AccountConsent(
                "co_1", "us_1", ConsentType.transfer, NOW.minusSeconds(10),
                NOW.plusSeconds(10), ConsentStatus.active)));
        when(transactions.sumCompletedTransferAmount("ac_1",
                Instant.parse("2026-09-07T15:00:00Z"), Instant.parse("2026-09-08T15:00:00Z")))
                .thenReturn(BigDecimal.ZERO);
    }

    @Test
    void 즐겨찾기_수취인을_확정하고_모든검증후_준비완료한다() {
        FavoriteRecipient favorite = mock(FavoriteRecipient.class);
        when(favorite.getBankName()).thenReturn("국민은행");
        when(favorite.getAccountNumber()).thenReturn("123456789012");
        when(favorite.getHolderName()).thenReturn("홍길동");
        when(favorites.findByUserIdAndAlias("us_1", "딸")).thenReturn(Optional.of(favorite));

        TransferPreparationService.PreparationResult result = service.prepare(command("딸", "50000"));

        assertThat(result.status()).isEqualTo(TransferPreparationService.PreparationResult.Status.READY);
        assertThat(result.transfer().recipientName()).isEqualTo("홍길동");
        assertThat(result.currentBalance()).isEqualByComparingTo("320000");
    }

    @Test
    void 출금동의가_없으면_수취인이나_잔액검증으로_진행하지_않는다() {
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(
                "us_1", ConsentType.transfer)).thenReturn(Optional.empty());

        TransferPreparationService.PreparationResult result = service.prepare(command("딸", "50000"));

        assertThat(result.failureReason()).isEqualTo(TransferPreparationService.FailureReason.CONSENT_REQUIRED);
        verify(favorites, never()).findByUserIdAndAlias("us_1", "딸");
    }

    @Test
    void 잔액부족은_현재잔액을_포함하고_거래를_만들지_않는다() {
        FavoriteRecipient favorite = mock(FavoriteRecipient.class);
        when(favorites.findByUserIdAndAlias("us_1", "딸")).thenReturn(Optional.of(favorite));

        TransferPreparationService.PreparationResult result = service.prepare(command("딸", "500000"));

        assertThat(result.failureReason())
                .isEqualTo(TransferPreparationService.FailureReason.INSUFFICIENT_BALANCE);
        assertThat(result.currentBalance()).isEqualByComparingTo("320000");
        verify(transactions, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void KST_당일누적액과_요청액이_일일한도를_넘으면_거부한다() {
        FavoriteRecipient favorite = mock(FavoriteRecipient.class);
        when(favorites.findByUserIdAndAlias("us_1", "딸")).thenReturn(Optional.of(favorite));
        when(transactions.sumCompletedTransferAmount("ac_1",
                Instant.parse("2026-09-07T15:00:00Z"), Instant.parse("2026-09-08T15:00:00Z")))
                .thenReturn(new BigDecimal("2980000"));

        TransferPreparationService.PreparationResult result = service.prepare(command("딸", "50000"));

        assertThat(result.failureReason()).isEqualTo(TransferPreparationService.FailureReason.LIMIT_EXCEEDED);
    }

    private static TransferPreparationService.PreparationCommand command(String alias, String amount) {
        return new TransferPreparationService.PreparationCommand(
                "us_1", "ac_1", alias, null, null, new BigDecimal(amount), null);
    }
}

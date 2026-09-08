package com.kbieum.backend.finance.inquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.AuthGatePort;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountConsentRepository;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.finance.account.Card;
import com.kbieum.backend.finance.account.CardRepository;
import com.kbieum.backend.finance.account.CardTransactionRepository;
import com.kbieum.backend.finance.account.InsurancePolicy;
import com.kbieum.backend.finance.account.InsurancePolicyRepository;
import com.kbieum.backend.finance.transfer.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FinanceInquiryServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountConsentRepository consents = mock(AccountConsentRepository.class);
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final CardRepository cards = mock(CardRepository.class);
    private final CardTransactionRepository cardTransactions = mock(CardTransactionRepository.class);
    private final InsurancePolicyRepository insurances = mock(InsurancePolicyRepository.class);
    private final AccountAccessAuthPort accessAuth = mock(AccountAccessAuthPort.class);
    private final AuthGatePort authGate = mock(AuthGatePort.class);
    private final FinanceInquiryService service = new FinanceInquiryService(
            accounts, consents, transactions, cards, cardTransactions, insurances, accessAuth, authGate,
            new FinanceInquiryProperties(30), Clock.fixed(NOW, ZoneOffset.UTC));
    private final Account account = new Account("ac_1", "us_1", "co_i", "국민은행",
            "1234-**-****56", "입출금", new BigDecimal("320000"), true, NOW, NOW);

    @BeforeEach
    void setUp() {
        when(accessAuth.authenticate("access", "dev_1")).thenReturn("us_1");
        when(authGate.isFresh("us_1", "dev_1")).thenReturn(true);
    }

    @Test
    void 계좌목록과_유효한_출금동의여부를_조회한다() {
        AccountConsent transfer = new AccountConsent("co_t", "us_1", ConsentType.transfer,
                NOW.minusSeconds(10), NOW.plusSeconds(10), ConsentStatus.active);
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc("us_1", ConsentType.transfer))
                .thenReturn(Optional.of(transfer));
        when(accounts.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(account));

        FinanceInquiryService.AccountInquiryResult result =
                service.findAccounts("Bearer access", "dev_1");

        assertThat(result.accounts()).containsExactly(account);
        assertThat(result.transferEnabled()).isTrue();
    }

    @Test
    void 만료시각이_지난_active_동의는_이체가능으로_보지_않는다() {
        AccountConsent expired = new AccountConsent("co_t", "us_1", ConsentType.transfer,
                NOW.minusSeconds(20), NOW, ConsentStatus.active);
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc("us_1", ConsentType.transfer))
                .thenReturn(Optional.of(expired));

        assertThat(service.findAccounts("Bearer access", "dev_1").transferEnabled()).isFalse();
    }

    @Test
    void 재인증이_신선하지_않으면_조회하지_않는다() {
        when(authGate.isFresh("us_1", "dev_1")).thenReturn(false);

        assertError(ErrorCode.REAUTH_REQUIRED,
                () -> service.findAccounts("Bearer access", "dev_1"));

        verify(accounts, never()).findAllByUserIdOrderByCreatedAt(any());
    }

    @Test
    void 사용자_소유계좌만_거래내역을_조회한다() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(account));

        service.findTransactions("Bearer access", "dev_1", "ac_1", "2026-09-01", "2026-09-08");

        verify(transactions)
                .findAllByAccountIdAndTransactedAtGreaterThanEqualAndTransactedAtLessThanOrderByTransactedAtDesc(
                        "ac_1", Instant.parse("2026-08-31T15:00:00Z"),
                        Instant.parse("2026-09-08T15:00:00Z"));
    }

    @Test
    void 기간이_없으면_KST_오늘을_포함한_최근_30일을_조회한다() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(account));
        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);

        service.findTransactions("Bearer access", "dev_1", "ac_1", null, null);

        verify(transactions)
                .findAllByAccountIdAndTransactedAtGreaterThanEqualAndTransactedAtLessThanOrderByTransactedAtDesc(
                        org.mockito.ArgumentMatchers.eq("ac_1"), from.capture(), to.capture());
        assertThat(from.getValue()).isEqualTo(Instant.parse("2026-08-09T15:00:00Z"));
        assertThat(to.getValue()).isEqualTo(Instant.parse("2026-09-08T15:00:00Z"));
    }

    @Test
    void 잘못된_기간과_다른사용자_계좌를_거부한다() {
        when(accounts.findByAccountIdAndUserId("ac_1", "us_1")).thenReturn(Optional.of(account));
        assertError(ErrorCode.VALIDATION_ERROR, () -> service.findTransactions(
                "Bearer access", "dev_1", "ac_1", "2026-09-09", "2026-09-08"));
        assertError(ErrorCode.VALIDATION_ERROR, () -> service.findTransactions(
                "Bearer access", "dev_1", "ac_1", "09-01-2026", null));

        when(accounts.findByAccountIdAndUserId("ac_other", "us_1")).thenReturn(Optional.empty());
        assertError(ErrorCode.NOT_FOUND, () -> service.findTransactions(
                "Bearer access", "dev_1", "ac_other", null, null));
    }

    @Test
    void 사용자_카드만_조회하고_KST_현재월_사용액을_집계한다() {
        Card card = mock(Card.class);
        when(card.getCardId()).thenReturn("cd_1");
        when(cards.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(card));
        when(cardTransactions.sumAmountByCardIdAndApprovedAtRange(
                "cd_1", Instant.parse("2026-08-31T15:00:00Z"),
                Instant.parse("2026-09-30T15:00:00Z")))
                .thenReturn(new BigDecimal("284300"));

        List<FinanceInquiryService.CardInquiryResult> result =
                service.findCards("Bearer access", "dev_1");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().card()).isSameAs(card);
        assertThat(result.getFirst().thisMonthAmount()).isEqualByComparingTo("284300");
    }

    @Test
    void 소유하지_않은_카드는_NOT_FOUND이고_사용내역을_조회하지_않는다() {
        when(cards.findByCardIdAndUserId("cd_other", "us_1")).thenReturn(Optional.empty());

        assertError(ErrorCode.NOT_FOUND, () -> service.findCardTransactions(
                "Bearer access", "dev_1", "cd_other"));

        verify(cardTransactions, never()).findAllByCardIdOrderByApprovedAtDesc(any());
    }

    @Test
    void 사용자_보험만_조회한다() {
        InsurancePolicy policy = mock(InsurancePolicy.class);
        when(insurances.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(policy));

        assertThat(service.findInsurances("Bearer access", "dev_1")).containsExactly(policy);
    }

    private static void assertError(ErrorCode code, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
                exception -> assertThat(exception.code()).isEqualTo(code));
    }
}

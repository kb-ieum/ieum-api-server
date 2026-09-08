package com.kbieum.backend.finance.account;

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
import com.kbieum.backend.contract.port.RepresentativeAccountPort;
import com.kbieum.backend.finance.adapter.AccountLinkPort;
import com.kbieum.backend.finance.adapter.LinkableAccount;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccountLinkServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private static final LinkableAccount EXTERNAL = new LinkableAccount(
            "ob_acc_1", "국민은행", "1234-**-****56", "입출금", new BigDecimal("320000"));

    private final AccountRepository accounts = mock(AccountRepository.class);
    private final AccountConsentRepository consents = mock(AccountConsentRepository.class);
    private final AccountLinkPort port = mock(AccountLinkPort.class);
    private final AccountAccessAuthPort auth = mock(AccountAccessAuthPort.class);
    private final RepresentativeAccountPort representativeAccounts = mock(RepresentativeAccountPort.class);
    private final AccountLinkService service = new AccountLinkService(
            accounts, consents, port, auth, representativeAccounts, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(auth.authenticate("access", "dev_1")).thenReturn("us_1");
        when(port.findByExternalAccountId("us_1", "ob_acc_1")).thenReturn(Optional.of(EXTERNAL));
        when(accounts.existsByUserId("us_1")).thenReturn(false);
        when(accounts.findByUserIdAndAccountNumberMasked("us_1", EXTERNAL.accountNumberMasked()))
                .thenReturn(Optional.empty());
        when(accounts.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(consents.save(any(AccountConsent.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void 첫_계좌는_대표계좌가_되고_두_동의가_활성화된다() {
        AccountLinkService.AccountLinkResult result = service.link("Bearer access", "dev_1",
                new AccountLinkRequest("tk_account", List.of("ob_acc_1"),
                        new AccountLinkRequest.Consents(true, true)));

        assertThat(result.accounts()).singleElement().satisfies(account -> {
            assertThat(account.isRepresentative()).isTrue();
            assertThat(account.getBalance()).isEqualByComparingTo("320000");
        });
        assertThat(result.consents()).extracting(AccountConsent::getConsentType)
                .containsExactly(ConsentType.inquiry, ConsentType.transfer);
        assertThat(result.consents().getFirst().getConsentExpiresAt()).isNull();
        assertThat(result.consents().getLast().getConsentExpiresAt())
                .isEqualTo(Instant.parse("2027-09-08T00:00:00Z"));
        verify(representativeAccounts).setRepresentativeAccount(
                "us_1", result.accounts().getFirst().getAccountId());
    }

    @Test
    void 출금동의를_선택하지_않으면_조회동의만_만든다() {
        AccountLinkService.AccountLinkResult result = service.link("Bearer access", "dev_1",
                new AccountLinkRequest("tk_account", List.of("ob_acc_1"),
                        new AccountLinkRequest.Consents(true, false)));

        assertThat(result.consents()).extracting(AccountConsent::getConsentType)
                .containsExactly(ConsentType.inquiry);
    }

    @Test
    void 조회동의가_false이면_ticket을_소비하지_않는다() {
        AccountLinkRequest request = new AccountLinkRequest("tk_account", List.of("ob_acc_1"),
                new AccountLinkRequest.Consents(false, true));

        assertThatThrownBy(() -> service.link("Bearer access", "dev_1", request))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
        verify(auth, never()).verifyAccountLinkTicket(any(), any());
    }

    @Test
    void 다른_목적의_ticket은_계좌연동에_사용할_수_없다() {
        org.mockito.Mockito.doThrow(new ApiException(ErrorCode.AUTH_FAILED,
                "계좌 연동용 인증 ticket이 아닙니다"))
                .when(auth).verifyAccountLinkTicket("tk_signup", "us_1");

        assertThatThrownBy(() -> service.link("Bearer access", "dev_1",
                new AccountLinkRequest("tk_signup", List.of("ob_acc_1"),
                        new AccountLinkRequest.Consents(true, true))))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 로그인한_사용자와_ticket의_사용자가_다르면_거부한다() {
        org.mockito.Mockito.doThrow(new ApiException(ErrorCode.AUTH_FAILED,
                "로그인 사용자와 인증한 전화번호가 다릅니다"))
                .when(auth).verifyAccountLinkTicket("tk_account", "us_1");

        assertThatThrownBy(() -> service.link("Bearer access", "dev_1",
                new AccountLinkRequest("tk_account", List.of("ob_acc_1"),
                        new AccountLinkRequest.Consents(true, true))))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }

    @Test
    void 출금이체_재동의는_기존_동의를_활성화하고_만료일을_갱신한다() {
        AccountConsent existing = new AccountConsent("co_1", "us_1", ConsentType.transfer,
                NOW.minusSeconds(100), NOW.minusSeconds(1), ConsentStatus.expired);
        when(consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc("us_1", ConsentType.transfer))
                .thenReturn(Optional.of(existing));

        AccountConsent renewed = service.renewTransferConsent("Bearer access", "dev_1",
                new TransferConsentRequest("tk_account"));

        assertThat(renewed.getStatus()).isEqualTo(ConsentStatus.active);
        assertThat(renewed.getConsentedAt()).isEqualTo(NOW);
        assertThat(renewed.getConsentExpiresAt()).isEqualTo(Instant.parse("2027-09-08T00:00:00Z"));
        verify(consents).save(existing);
    }
}

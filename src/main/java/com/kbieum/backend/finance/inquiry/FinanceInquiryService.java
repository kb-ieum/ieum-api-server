package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.AuthGatePort;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountConsentRepository;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.account.Card;
import com.kbieum.backend.finance.account.CardRepository;
import com.kbieum.backend.finance.account.CardTransaction;
import com.kbieum.backend.finance.account.CardTransactionRepository;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.finance.account.InsurancePolicy;
import com.kbieum.backend.finance.account.InsurancePolicyRepository;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import com.kbieum.backend.finance.transfer.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FinanceInquiryService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final AccountRepository accountRepository;
    private final AccountConsentRepository consentRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final CardRepository cardRepository;
    private final CardTransactionRepository cardTransactionRepository;
    private final InsurancePolicyRepository insurancePolicyRepository;
    private final AccountAccessAuthPort accessAuthPort;
    private final AuthGatePort authGatePort;
    private final FinanceInquiryProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AccountInquiryResult findAccounts(String authorization, String deviceId) {
        String userId = authenticateAndRequireFresh(authorization, deviceId);
        boolean transferEnabled = consentRepository
                .findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(userId, ConsentType.transfer)
                .filter(consent -> isActive(consent, clock.instant()))
                .isPresent();
        return new AccountInquiryResult(
                accountRepository.findAllByUserIdOrderByCreatedAt(userId), transferEnabled);
    }

    @Transactional(readOnly = true)
    public List<FinancialTransaction> findTransactions(String authorization, String deviceId,
                                                       String accountId, String from, String to) {
        String userId = authenticateAndRequireFresh(authorization, deviceId);
        if (accountId == null || accountId.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "account_id가 필요합니다");
        }
        Account account = accountRepository.findByAccountIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "계좌를 찾을 수 없습니다"));
        DateRange range = dateRange(from, to);
        return transactionRepository
                .findAllByAccountIdAndTransactedAtGreaterThanEqualAndTransactedAtLessThanOrderByTransactedAtDesc(
                        account.getAccountId(), range.fromInclusive(), range.toExclusive());
    }

    @Transactional(readOnly = true)
    public List<CardInquiryResult> findCards(String authorization, String deviceId) {
        String userId = authenticateAndRequireFresh(authorization, deviceId);
        LocalDate month = LocalDate.now(clock.withZone(SEOUL)).withDayOfMonth(1);
        Instant from = month.atStartOfDay(SEOUL).toInstant();
        Instant to = month.plusMonths(1).atStartOfDay(SEOUL).toInstant();
        return cardRepository.findAllByUserIdOrderByCreatedAt(userId).stream()
                .map(card -> new CardInquiryResult(card,
                        cardTransactionRepository.sumAmountByCardIdAndApprovedAtRange(
                                card.getCardId(), from, to)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CardTransaction> findCardTransactions(String authorization, String deviceId,
                                                      String cardId) {
        String userId = authenticateAndRequireFresh(authorization, deviceId);
        Card card = cardRepository.findByCardIdAndUserId(cardId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "카드를 찾을 수 없습니다"));
        return cardTransactionRepository.findAllByCardIdOrderByApprovedAtDesc(card.getCardId());
    }

    @Transactional(readOnly = true)
    public List<InsurancePolicy> findInsurances(String authorization, String deviceId) {
        String userId = authenticateAndRequireFresh(authorization, deviceId);
        return insurancePolicyRepository.findAllByUserIdOrderByCreatedAt(userId);
    }

    @Transactional(readOnly = true)
    public AccountInquiryResult findAccountsForConversation(String userId, String deviceId) {
        requireFresh(userId, deviceId);
        boolean transferEnabled = consentRepository
                .findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(userId, ConsentType.transfer)
                .filter(consent -> isActive(consent, clock.instant()))
                .isPresent();
        return new AccountInquiryResult(
                accountRepository.findAllByUserIdOrderByCreatedAt(userId), transferEnabled);
    }

    @Transactional(readOnly = true)
    public List<FinancialTransaction> findTransactionsForConversation(String userId, String accountId) {
        DateRange range = dateRange(null, null);
        return transactionRepository
                .findAllByAccountIdAndTransactedAtGreaterThanEqualAndTransactedAtLessThanOrderByTransactedAtDesc(
                        accountId, range.fromInclusive(), range.toExclusive());
    }

    @Transactional(readOnly = true)
    public List<CardInquiryResult> findCardsForConversation(String userId, String deviceId) {
        requireFresh(userId, deviceId);
        LocalDate month = LocalDate.now(clock.withZone(SEOUL)).withDayOfMonth(1);
        Instant from = month.atStartOfDay(SEOUL).toInstant();
        Instant to = month.plusMonths(1).atStartOfDay(SEOUL).toInstant();
        return cardRepository.findAllByUserIdOrderByCreatedAt(userId).stream()
                .map(card -> new CardInquiryResult(card,
                        cardTransactionRepository.sumAmountByCardIdAndApprovedAtRange(
                                card.getCardId(), from, to)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CardTransaction> findCardTransactionsForConversation(String userId, String cardId) {
        return cardTransactionRepository.findAllByCardIdOrderByApprovedAtDesc(cardId);
    }

    @Transactional(readOnly = true)
    public List<InsurancePolicy> findInsurancesForConversation(String userId, String deviceId) {
        requireFresh(userId, deviceId);
        return insurancePolicyRepository.findAllByUserIdOrderByCreatedAt(userId);
    }

    private String authenticateAndRequireFresh(String authorization, String deviceId) {
        String userId = accessAuthPort.authenticate(bearerToken(authorization), deviceId);
        requireFresh(userId, deviceId);
        return userId;
    }

    private void requireFresh(String userId, String deviceId) {
        if (!authGatePort.isFresh(userId, deviceId)) {
            throw new ApiException(ErrorCode.REAUTH_REQUIRED, "최근 본인인증이 필요합니다");
        }
    }

    private DateRange dateRange(String from, String to) {
        try {
            LocalDate today = LocalDate.now(clock.withZone(SEOUL));
            LocalDate fromDate = blank(from) ? today.minusDays(properties.defaultLookbackDays() - 1L)
                    : LocalDate.parse(from);
            LocalDate toDate = blank(to) ? today : LocalDate.parse(to);
            if (fromDate.isAfter(toDate)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "from은 to보다 늦을 수 없습니다");
            }
            return new DateRange(fromDate.atStartOfDay(SEOUL).toInstant(),
                    toDate.plusDays(1).atStartOfDay(SEOUL).toInstant());
        } catch (DateTimeException exception) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "날짜는 YYYY-MM-DD 형식이어야 합니다");
        }
    }

    private static boolean isActive(AccountConsent consent, Instant now) {
        return consent.getStatus() == ConsentStatus.active
                && (consent.getConsentExpiresAt() == null || now.isBefore(consent.getConsentExpiresAt()));
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    public record AccountInquiryResult(List<Account> accounts, boolean transferEnabled) {}
    public record CardInquiryResult(Card card, BigDecimal thisMonthAmount) {}
    private record DateRange(Instant fromInclusive, Instant toExclusive) {}
}

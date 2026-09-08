package com.kbieum.backend.finance.payment;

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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BillPaymentPreparationService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final AccountRepository accounts;
    private final AccountConsentRepository consents;
    private final FinancialTransactionRepository transactions;
    private final TransferProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PreparationResult prepare(PreparationCommand command) {
        if (command == null || blank(command.userId()) || blank(command.accountId())
                || blank(command.payee()) || command.amount() == null || command.amount().signum() <= 0) {
            return PreparationResult.failed(FailureReason.INVALID_REQUEST, null);
        }
        Account account = accounts.findByAccountIdAndUserId(command.accountId(), command.userId()).orElse(null);
        if (account == null) {
            return PreparationResult.failed(FailureReason.ACCOUNT_NOT_FOUND, null);
        }
        if (!hasActiveTransferConsent(command.userId())) {
            return PreparationResult.failed(FailureReason.CONSENT_REQUIRED, account.getBalance());
        }
        if (account.getBalance().compareTo(command.amount()) < 0) {
            return PreparationResult.failed(FailureReason.INSUFFICIENT_BALANCE, account.getBalance());
        }
        if (command.amount().compareTo(properties.perTransactionLimit()) > 0
                || completedToday(account.getAccountId()).add(command.amount())
                        .compareTo(properties.dailyLimit()) > 0) {
            return PreparationResult.failed(FailureReason.LIMIT_EXCEEDED, account.getBalance());
        }
        return PreparationResult.ready(new PreparedBillPayment(
                account.getAccountId(), command.payee().trim(), command.amount()), account.getBalance());
    }

    private boolean hasActiveTransferConsent(String userId) {
        Instant now = clock.instant();
        return consents.findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(userId, ConsentType.transfer)
                .filter(consent -> active(consent, now))
                .isPresent();
    }

    private BigDecimal completedToday(String accountId) {
        LocalDate today = LocalDate.now(clock.withZone(SEOUL));
        return transactions.sumCompletedTransferAmount(accountId,
                today.atStartOfDay(SEOUL).toInstant(), today.plusDays(1).atStartOfDay(SEOUL).toInstant());
    }

    private static boolean active(AccountConsent consent, Instant now) {
        return consent.getStatus() == ConsentStatus.active
                && (consent.getConsentExpiresAt() == null || now.isBefore(consent.getConsentExpiresAt()));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    public record PreparationCommand(String userId, String accountId, String payee, BigDecimal amount) {}

    public record PreparedBillPayment(String accountId, String payee, BigDecimal amount) {}

    public record PreparationResult(
            Status status,
            FailureReason failureReason,
            PreparedBillPayment payment,
            BigDecimal currentBalance
    ) {
        public enum Status { READY, FAILED }

        static PreparationResult ready(PreparedBillPayment payment, BigDecimal currentBalance) {
            return new PreparationResult(Status.READY, null, payment, currentBalance);
        }

        static PreparationResult failed(FailureReason reason, BigDecimal currentBalance) {
            return new PreparationResult(Status.FAILED, reason, null, currentBalance);
        }
    }

    public enum FailureReason {
        INVALID_REQUEST,
        ACCOUNT_NOT_FOUND,
        CONSENT_REQUIRED,
        INSUFFICIENT_BALANCE,
        LIMIT_EXCEEDED
    }
}

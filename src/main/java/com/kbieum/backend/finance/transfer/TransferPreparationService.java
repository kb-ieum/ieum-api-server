package com.kbieum.backend.finance.transfer;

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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransferPreparationService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final AccountRepository accountRepository;
    private final AccountConsentRepository consentRepository;
    private final FavoriteRecipientRepository favoriteRepository;
    private final FinancialTransactionRepository transactionRepository;
    private final TransferPort transferPort;
    private final TransferProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PreparationResult prepare(PreparationCommand command) {
        if (command == null || blank(command.userId()) || blank(command.fromAccountId())
                || command.amount() == null || command.amount().signum() <= 0) {
            return PreparationResult.failed(FailureReason.INVALID_REQUEST, null);
        }
        Account account = accountRepository
                .findByAccountIdAndUserId(command.fromAccountId(), command.userId())
                .orElse(null);
        if (account == null) {
            return PreparationResult.failed(FailureReason.ACCOUNT_NOT_FOUND, null);
        }
        if (!hasActiveTransferConsent(command.userId())) {
            return PreparationResult.failed(FailureReason.CONSENT_REQUIRED, account.getBalance());
        }
        Optional<Recipient> recipient = resolveRecipient(command);
        if (recipient.isEmpty()) {
            return PreparationResult.failed(FailureReason.INVALID_RECIPIENT, account.getBalance());
        }
        if (account.getBalance().compareTo(command.amount()) < 0) {
            return PreparationResult.failed(FailureReason.INSUFFICIENT_BALANCE, account.getBalance());
        }
        if (command.amount().compareTo(properties.perTransactionLimit()) > 0
                || completedToday(account.getAccountId()).add(command.amount())
                        .compareTo(properties.dailyLimit()) > 0) {
            return PreparationResult.failed(FailureReason.LIMIT_EXCEEDED, account.getBalance());
        }
        return PreparationResult.ready(new PreparedTransfer(account.getAccountId(), recipient.get().bankName(),
                recipient.get().accountNumber(), recipient.get().holderName(), command.amount(), command.memo()),
                account.getBalance());
    }

    private boolean hasActiveTransferConsent(String userId) {
        Instant now = clock.instant();
        return consentRepository
                .findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(userId, ConsentType.transfer)
                .filter(consent -> active(consent, now))
                .isPresent();
    }

    private Optional<Recipient> resolveRecipient(PreparationCommand command) {
        if (!blank(command.recipientAlias())) {
            return favoriteRepository.findByUserIdAndAlias(command.userId(), command.recipientAlias())
                    .map(this::recipientFromFavorite);
        }
        if (blank(command.toBankCode()) || blank(command.toAccountNumber())) {
            return Optional.empty();
        }
        return transferPort.resolveRecipient(command.toBankCode(), command.toAccountNumber())
                .map(recipient -> new Recipient(recipient.bankName(), recipient.accountNumber(),
                        recipient.holderName()));
    }

    private Recipient recipientFromFavorite(FavoriteRecipient favorite) {
        return new Recipient(favorite.getBankName(), favorite.getAccountNumber(), favorite.getHolderName());
    }

    private BigDecimal completedToday(String accountId) {
        LocalDate today = LocalDate.now(clock.withZone(SEOUL));
        return transactionRepository.sumCompletedTransferAmount(accountId,
                today.atStartOfDay(SEOUL).toInstant(), today.plusDays(1).atStartOfDay(SEOUL).toInstant());
    }

    private static boolean active(AccountConsent consent, Instant now) {
        return consent.getStatus() == ConsentStatus.active
                && (consent.getConsentExpiresAt() == null || now.isBefore(consent.getConsentExpiresAt()));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    public record PreparationCommand(
            String userId,
            String fromAccountId,
            String recipientAlias,
            String toBankCode,
            String toAccountNumber,
            BigDecimal amount,
            String memo
    ) {}

    public record PreparedTransfer(
            String fromAccountId,
            String toBank,
            String toAccountNumber,
            String recipientName,
            BigDecimal amount,
            String memo
    ) {}

    public record PreparationResult(
            Status status,
            FailureReason failureReason,
            PreparedTransfer transfer,
            BigDecimal currentBalance
    ) {
        public enum Status { READY, FAILED }

        static PreparationResult ready(PreparedTransfer transfer, BigDecimal currentBalance) {
            return new PreparationResult(Status.READY, null, transfer, currentBalance);
        }

        static PreparationResult failed(FailureReason reason, BigDecimal currentBalance) {
            return new PreparationResult(Status.FAILED, reason, null, currentBalance);
        }
    }

    public enum FailureReason {
        INVALID_REQUEST,
        ACCOUNT_NOT_FOUND,
        CONSENT_REQUIRED,
        INVALID_RECIPIENT,
        INSUFFICIENT_BALANCE,
        LIMIT_EXCEEDED
    }

    private record Recipient(String bankName, String accountNumber, String holderName) {}
}

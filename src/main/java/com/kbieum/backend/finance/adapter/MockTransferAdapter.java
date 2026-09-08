package com.kbieum.backend.finance.adapter;

import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MockTransferAdapter implements TransferPort {
    private static final String DEMO_ACCOUNT_NUMBER = "123456789012";

    private final AccountRepository accountRepository;
    private final MockTransferProperties properties;
    private final Clock clock;

    @Override
    public Optional<ResolvedRecipient> resolveRecipient(String bankCode, String accountNumber) {
        if (properties.failureMode() == MockTransferProperties.FailureMode.unknown_account
                || !DEMO_ACCOUNT_NUMBER.equals(accountNumber)) {
            return Optional.empty();
        }
        return Optional.of(new ResolvedRecipient("국민은행", DEMO_ACCOUNT_NUMBER, "홍○○"));
    }

    @Override
    public TransferResult transfer(TransferCommand command) {
        return switch (properties.failureMode()) {
            case timeout -> TransferResult.unknown();
            case insufficient_balance -> TransferResult.failed(
                    TransferResult.FailureReason.INSUFFICIENT_BALANCE);
            case limit_exceeded -> TransferResult.failed(
                    TransferResult.FailureReason.LIMIT_EXCEEDED);
            case unknown_account -> TransferResult.failed(
                    TransferResult.FailureReason.INVALID_RECIPIENT);
            case none -> execute(command);
        };
    }

    private TransferResult execute(TransferCommand command) {
        Account account = accountRepository.findById(command.fromAccountId()).orElse(null);
        if (account == null) {
            return TransferResult.failed(TransferResult.FailureReason.UPSTREAM_ERROR);
        }
        if (account.getBalance().compareTo(command.amount()) < 0) {
            return TransferResult.failed(TransferResult.FailureReason.INSUFFICIENT_BALANCE);
        }
        account.withdraw(command.amount(), clock.instant());
        return TransferResult.success("mock_" + UUID.randomUUID(), account.getBalance());
    }
}

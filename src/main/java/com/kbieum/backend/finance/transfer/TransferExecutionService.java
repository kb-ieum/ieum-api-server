package com.kbieum.backend.finance.transfer;

import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransferExecutionService {
    private final FinancialTransactionRepository transactionRepository;
    private final TransferPort transferPort;
    private final TransferProperties properties;
    private final Clock clock;

    @Transactional
    public synchronized ExecutionResult execute(ProgressId progressId, String taskInstanceId,
                                                TransferPreparationService.PreparedTransfer prepared) {
        FinancialTransaction existing = transactionRepository.findByIdempotencyKey(progressId.value())
                .orElse(null);
        if (existing != null) {
            return ExecutionResult.existing(existing);
        }

        FinancialTransaction transaction = new FinancialTransaction(
                "tx_" + UUID.randomUUID(), prepared.fromAccountId(), taskInstanceId,
                progressId.value(), prepared.amount(), prepared.recipientName(), prepared.memo(), clock.instant());
        transactionRepository.saveAndFlush(transaction);

        TransferPort.TransferResult result = transferPort.transfer(new TransferPort.TransferCommand(
                progressId, prepared.fromAccountId(), prepared.toBank(), prepared.toAccountNumber(),
                prepared.amount(), prepared.recipientName(), prepared.memo()));
        switch (result.status()) {
            case SUCCESS -> transaction.complete(result.providerTransactionId(), result.balanceAfter(), clock.instant());
            case FAILED -> transaction.fail(clock.instant());
            case UNKNOWN -> transaction.markUnknown(clock.instant(), clock.instant().plus(properties.unknownRecheckDelay()));
        }
        return new ExecutionResult(transaction, result.failureReason(), false);
    }

    public record ExecutionResult(
            FinancialTransaction transaction,
            TransferPort.TransferResult.FailureReason failureReason,
            boolean reused
    ) {
        static ExecutionResult existing(FinancialTransaction transaction) {
            return new ExecutionResult(transaction, null, true);
        }
    }
}

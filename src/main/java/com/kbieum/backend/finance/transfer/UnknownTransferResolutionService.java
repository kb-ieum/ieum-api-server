package com.kbieum.backend.finance.transfer;

import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UnknownTransferResolutionService {
    private final FinancialTransactionRepository transactions;
    private final TransferPort transferPort;
    private final TaskProgressPort taskProgressPort;
    private final Clock clock;

    @Transactional
    public void resolveOnce(String transactionId) {
        FinancialTransaction transaction = transactions.findByIdForUpdate(transactionId).orElse(null);
        if (transaction == null || transaction.getStatus() != TransactionStatus.unknown
                || transaction.getUnknownRecheckedAt() != null
                || transaction.getUnknownRecheckDueAt() == null
                || clock.instant().isBefore(transaction.getUnknownRecheckDueAt())) {
            return;
        }

        TransferPort.TransferResult result = transferPort.findResult(
                new ProgressId(transaction.getIdempotencyKey()), transaction.getProviderTransactionId());
        transaction.recordUnknownRecheck(clock.instant());

        switch (result.status()) {
            case SUCCESS -> {
                transaction.complete(result.providerTransactionId(), result.balanceAfter(), clock.instant());
                taskProgressPort.completeStep(new ProgressId(transaction.getIdempotencyKey()));
            }
            case FAILED -> {
                transaction.fail(clock.instant());
                taskProgressPort.failStep(new ProgressId(transaction.getIdempotencyKey()));
            }
            case UNKNOWN -> {
                // 명세상 즉시 재조회는 한 번뿐이다. 확정되지 않으면 unknown으로 유지한다.
            }
        }
    }

}

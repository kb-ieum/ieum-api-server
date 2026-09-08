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
        // ID가 애플리케이션에서 미리 부여된 엔티티라 save()는 merge를 사용한다.
        // 이후 상태 전이는 saveAndFlush가 반환한 영속 인스턴스에 적용해야 한다.
        transaction = transactionRepository.saveAndFlush(transaction);

        TransferPort.TransferResult result = transferPort.transfer(new TransferPort.TransferCommand(
                progressId, prepared.fromAccountId(), prepared.toBank(), prepared.toAccountNumber(),
                prepared.amount(), prepared.recipientName(), prepared.memo()));
        switch (result.status()) {
            case SUCCESS -> transaction.complete(result.providerTransactionId(), result.balanceAfter(), clock.instant());
            case FAILED -> transaction.fail(clock.instant());
            case UNKNOWN -> transaction.markUnknown(clock.instant(), clock.instant().plus(properties.unknownRecheckDelay()));
        }
        // 외부 이체 결과까지 같은 호출 안에서 확정한다. 최초 pending INSERT만 flush한 채
        // 반환하면 이후 조회가 성공 응답과 다른 상태를 관찰할 수 있다.
        transactionRepository.flush();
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

package com.kbieum.backend.finance.adapter;

import com.kbieum.backend.contract.value.ProgressId;
import java.math.BigDecimal;
import java.util.Optional;

public interface TransferPort {
    Optional<ResolvedRecipient> resolveRecipient(String bankCode, String accountNumber);
    TransferResult transfer(TransferCommand command);
    TransferResult findResult(ProgressId idempotencyKey, String providerTransactionId);

    record TransferCommand(
            ProgressId idempotencyKey,
            String fromAccountId,
            String toBank,
            String toAccountNumber,
            BigDecimal amount,
            String recipientName,
            String memo
    ) {}

    record ResolvedRecipient(String bankName, String accountNumber, String holderName) {}

    record TransferResult(
            Status status,
            FailureReason failureReason,
            String providerTransactionId,
            BigDecimal balanceAfter
    ) {
        public enum Status { SUCCESS, FAILED, UNKNOWN }
        public enum FailureReason {
            INSUFFICIENT_BALANCE, LIMIT_EXCEEDED, INVALID_RECIPIENT, UPSTREAM_ERROR
        }

        public static TransferResult success(String providerTransactionId, BigDecimal balanceAfter) {
            return new TransferResult(Status.SUCCESS, null, providerTransactionId, balanceAfter);
        }

        public static TransferResult failed(FailureReason reason) {
            return new TransferResult(Status.FAILED, reason, null, null);
        }

        public static TransferResult unknown() {
            return new TransferResult(Status.UNKNOWN, null, null, null);
        }
    }
}

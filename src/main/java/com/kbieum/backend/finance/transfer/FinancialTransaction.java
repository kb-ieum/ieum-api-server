package com.kbieum.backend.finance.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "\"transaction\"")
@Getter
public class FinancialTransaction {
    @Id @Column(name = "transaction_id", columnDefinition = "text")
    private String transactionId;
    @Column(name = "account_id", nullable = false, columnDefinition = "text")
    private String accountId;
    @Column(name = "task_instance_id", columnDefinition = "text")
    private String taskInstanceId;
    @Column(name = "idempotency_key", unique = true, columnDefinition = "text")
    private String idempotencyKey;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, columnDefinition = "text")
    private TransactionStatus status;
    @Column(name = "transaction_type", nullable = false, columnDefinition = "text")
    private String transactionType;
    @Column(name = "amount", nullable = false)
    private BigDecimal amount;
    @Column(name = "counterparty_name", columnDefinition = "text")
    private String counterpartyName;
    @Column(name = "memo", columnDefinition = "text")
    private String memo;
    @Column(name = "transacted_at", nullable = false)
    private Instant transactedAt;
    @Column(name = "balance_after")
    private BigDecimal balanceAfter;
    @Column(name = "provider_transaction_id", columnDefinition = "text")
    private String providerTransactionId;
    @Column(name = "unknown_recheck_due_at")
    private Instant unknownRecheckDueAt;
    @Column(name = "unknown_rechecked_at")
    private Instant unknownRecheckedAt;

    protected FinancialTransaction() {}

    public FinancialTransaction(String transactionId, String accountId, String taskInstanceId,
                                String idempotencyKey, BigDecimal amount, String counterpartyName,
                                String memo, Instant transactedAt) {
        this.transactionId = transactionId;
        this.accountId = accountId;
        this.taskInstanceId = taskInstanceId;
        this.idempotencyKey = idempotencyKey;
        this.status = TransactionStatus.pending;
        this.transactionType = "이체";
        this.amount = amount;
        this.counterpartyName = counterpartyName;
        this.memo = memo;
        this.transactedAt = transactedAt;
    }

    public void complete(String providerTransactionId, BigDecimal balanceAfter, Instant completedAt) {
        status = TransactionStatus.completed;
        this.providerTransactionId = providerTransactionId;
        this.balanceAfter = balanceAfter;
        transactedAt = completedAt;
        unknownRecheckDueAt = null;
    }

    public void fail(Instant failedAt) {
        status = TransactionStatus.failed;
        balanceAfter = null;
        transactedAt = failedAt;
        unknownRecheckDueAt = null;
    }

    public void markUnknown(Instant checkedAt, Instant recheckDueAt) {
        status = TransactionStatus.unknown;
        balanceAfter = null;
        transactedAt = checkedAt;
        unknownRecheckDueAt = recheckDueAt;
    }

    public void recordUnknownRecheck(Instant checkedAt) {
        unknownRecheckedAt = checkedAt;
        unknownRecheckDueAt = null;
    }

}

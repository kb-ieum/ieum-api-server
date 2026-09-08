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

    protected FinancialTransaction() {}
}

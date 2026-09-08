package com.kbieum.backend.finance.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "card_transaction")
@Getter
public class CardTransaction {
    @Id @Column(name = "card_tx_id", columnDefinition = "text")
    private String cardTransactionId;
    @Column(name = "card_id", nullable = false, columnDefinition = "text")
    private String cardId;
    @Column(name = "merchant_name", nullable = false, columnDefinition = "text")
    private String merchantName;
    @Column(name = "amount", nullable = false)
    private BigDecimal amount;
    @Column(name = "approved_at", nullable = false)
    private Instant approvedAt;

    protected CardTransaction() {}
}

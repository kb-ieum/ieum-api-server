package com.kbieum.backend.finance.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "account")
@Getter
public class Account {
    @Id @Column(name = "account_id", columnDefinition = "text")
    private String accountId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Column(name = "last_synced_consent_id", columnDefinition = "text")
    private String lastSyncedConsentId;
    @Column(name = "bank_name", nullable = false, columnDefinition = "text")
    private String bankName;
    @Column(name = "account_number_masked", nullable = false, columnDefinition = "text")
    private String accountNumberMasked;
    @Column(name = "account_type", nullable = false, columnDefinition = "text")
    private String accountType;
    @Column(name = "balance", nullable = false)
    private BigDecimal balance;
    @Column(name = "is_representative", nullable = false)
    private boolean representative;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Account() {}

    public Account(String accountId, String userId, String lastSyncedConsentId, String bankName,
                   String accountNumberMasked, String accountType, BigDecimal balance,
                   boolean representative, Instant createdAt, Instant updatedAt) {
        this.accountId = accountId;
        this.userId = userId;
        this.lastSyncedConsentId = lastSyncedConsentId;
        this.bankName = bankName;
        this.accountNumberMasked = accountNumberMasked;
        this.accountType = accountType;
        this.balance = balance;
        this.representative = representative;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void withdraw(BigDecimal amount, Instant withdrawnAt) {
        if (amount.signum() <= 0 || balance.compareTo(amount) < 0) {
            throw new IllegalArgumentException("출금할 수 없는 금액입니다");
        }
        balance = balance.subtract(amount);
        updatedAt = withdrawnAt;
    }

    public void changeRepresentative(boolean representative, Instant changedAt) {
        this.representative = representative;
        this.updatedAt = changedAt;
    }
}

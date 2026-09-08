package com.kbieum.backend.finance.preference;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "favorite_recipient", uniqueConstraints =
        @UniqueConstraint(columnNames = {"user_id", "alias"}))
@Getter
public class FavoriteRecipient {
    @Id @Column(name = "favorite_id", columnDefinition = "text")
    private String favoriteId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Column(name = "alias", nullable = false, columnDefinition = "text")
    private String alias;
    @Column(name = "account_number", nullable = false, columnDefinition = "text")
    private String accountNumber;
    @Column(name = "bank_name", nullable = false, columnDefinition = "text")
    private String bankName;
    @Column(name = "holder_name", nullable = false, columnDefinition = "text")
    private String holderName;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FavoriteRecipient() {}

    public FavoriteRecipient(String favoriteId, String userId, String alias, String accountNumber,
                             String bankName, String holderName, Instant createdAt) {
        this.favoriteId = favoriteId;
        this.userId = userId;
        this.alias = alias;
        this.accountNumber = accountNumber;
        this.bankName = bankName;
        this.holderName = holderName;
        this.createdAt = createdAt;
    }
}

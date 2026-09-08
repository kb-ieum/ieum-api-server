package com.kbieum.backend.finance.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;

@Entity
@Table(name = "account_consent")
@Getter
public class AccountConsent {
    @Id @Column(name = "consent_id", columnDefinition = "text")
    private String consentId;
    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;
    @Enumerated(EnumType.STRING) @Column(name = "consent_type", nullable = false, columnDefinition = "text")
    private ConsentType consentType;
    @Column(name = "consented_at", nullable = false)
    private Instant consentedAt;
    @Column(name = "consent_expires_at")
    private Instant consentExpiresAt;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, columnDefinition = "text")
    private ConsentStatus status;

    protected AccountConsent() {}

    public AccountConsent(String consentId, String userId, ConsentType consentType,
                          Instant consentedAt, Instant consentExpiresAt, ConsentStatus status) {
        this.consentId = consentId;
        this.userId = userId;
        this.consentType = consentType;
        this.consentedAt = consentedAt;
        this.consentExpiresAt = consentExpiresAt;
        this.status = status;
    }

    public void activate(Instant consentedAt, Instant consentExpiresAt) {
        this.consentedAt = consentedAt;
        this.consentExpiresAt = consentExpiresAt;
        this.status = ConsentStatus.active;
    }
}

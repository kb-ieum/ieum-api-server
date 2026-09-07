package com.kbieum.backend.auth.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

@Entity
@Table(name = "auth_session")
@Getter
public class AuthSession {
    @Id
    @Column(name = "session_id", columnDefinition = "text")
    private String sessionId;

    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;

    @Column(name = "device_id", nullable = false, columnDefinition = "text")
    private String deviceId;

    @Column(name = "access_token_hash", nullable = false, columnDefinition = "text")
    private String accessTokenHash;

    @Column(name = "refresh_token_hash", nullable = false, columnDefinition = "text")
    private String refreshTokenHash;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    // TODO(spec): settle access/refresh expiry semantics; do not invent extra columns.
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AuthSession() {
    }

    /** Accepts hashes only; token issuance and hashing belong to the calling service. */
    public AuthSession(String sessionId, String userId, String deviceId,
                       String accessTokenHash, String refreshTokenHash,
                       Instant issuedAt, Instant expiresAt) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.deviceId = deviceId;
        this.accessTokenHash = accessTokenHash;
        this.refreshTokenHash = refreshTokenHash;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    public void revoke(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }
}

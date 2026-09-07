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

    /** Refresh Token 만료 시각. Access Token 만료 시각은 JWT에 포함한다. */
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected AuthSession() {
    }

    /** 토큰 해시만 받는다. 토큰 발급과 해시는 호출하는 서비스가 담당한다. */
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

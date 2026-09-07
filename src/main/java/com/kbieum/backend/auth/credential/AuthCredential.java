package com.kbieum.backend.auth.credential;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

/** Stores an already encoded BCrypt hash or public key; never raw PIN/private key. */
@Entity
@Table(name = "auth_credential")
@Getter
public class AuthCredential {
    @Id
    @Column(name = "credential_id", columnDefinition = "text")
    private String credentialId;

    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;

    @Column(name = "device_id", nullable = false, columnDefinition = "text")
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, columnDefinition = "text")
    private CredentialType credentialType;

    @Column(name = "credential_key", nullable = false, columnDefinition = "text")
    private String credentialKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Null until this credential is used for the first time. */
    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected AuthCredential() {
    }

    private AuthCredential(String id, String userId, String deviceId,
                           CredentialType type, String encodedKey, Instant createdAt) {
        this.credentialId = id;
        this.userId = userId;
        this.deviceId = deviceId;
        this.credentialType = type;
        this.credentialKey = encodedKey;
        this.createdAt = createdAt;
    }

    /** The caller must encode the PIN with BCryptPasswordEncoder before calling. */
    public static AuthCredential pin(String id, String userId, String deviceId,
                                     String bcryptHash, Instant createdAt) {
        return new AuthCredential(id, userId, deviceId, CredentialType.PIN, bcryptHash, createdAt);
    }

    /** X.509 DER public key encoded as unpadded Base64URL (Android Keystore). */
    public static AuthCredential biometric(String id, String userId, String deviceId,
                                           String publicKeyBase64Url, Instant createdAt) {
        return new AuthCredential(id, userId, deviceId, CredentialType.BIOMETRIC,
                publicKeyBase64Url, createdAt);
    }

    public void recordUsage(Instant usedAt) {
        this.lastUsedAt = usedAt;
    }

    /** Replaces a key invalidated by an Android Keystore reset or app reinstall. */
    public void replaceBiometricPublicKey(String publicKeyBase64Url) {
        if (credentialType != CredentialType.BIOMETRIC) {
            throw new IllegalStateException("Only a biometric credential has a public key");
        }
        this.credentialKey = publicKeyBase64Url;
    }
}

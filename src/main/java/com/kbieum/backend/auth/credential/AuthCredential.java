package com.kbieum.backend.auth.credential;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

/** 이미 변환된 BCrypt 해시 또는 공개키를 저장한다. PIN 원문과 개인키는 받지 않는다. */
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

    /** 이 인증수단을 처음 사용하기 전에는 null이다. */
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

    /** 호출자는 PIN을 BCryptPasswordEncoder로 변환한 뒤 전달해야 한다. */
    public static AuthCredential pin(String id, String userId, String deviceId,
                                     String bcryptHash, Instant createdAt) {
        return new AuthCredential(id, userId, deviceId, CredentialType.PIN, bcryptHash, createdAt);
    }

    /** Android Keystore 공개키를 X.509 DER의 패딩 없는 Base64URL 문자열로 받는다. */
    public static AuthCredential biometric(String id, String userId, String deviceId,
                                           String publicKeyBase64Url, Instant createdAt) {
        return new AuthCredential(id, userId, deviceId, CredentialType.BIOMETRIC,
                publicKeyBase64Url, createdAt);
    }

    public void recordUsage(Instant usedAt) {
        this.lastUsedAt = usedAt;
    }

    /** Android Keystore 초기화나 앱 재설치로 기존 키가 무효화됐을 때 공개키를 교체한다. */
    public void replaceBiometricPublicKey(String publicKeyBase64Url) {
        if (credentialType != CredentialType.BIOMETRIC) {
            throw new IllegalStateException("생체 인증수단만 공개키를 교체할 수 있습니다");
        }
        this.credentialKey = publicKeyBase64Url;
    }
}

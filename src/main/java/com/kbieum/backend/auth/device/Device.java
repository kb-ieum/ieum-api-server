package com.kbieum.backend.auth.device;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import java.time.Instant;

@Entity
@Table(name = "device")
@Getter
public class Device {
    @Id
    @Column(name = "device_id", columnDefinition = "text")
    private String deviceId;

    @Column(name = "user_id", nullable = false, columnDefinition = "text")
    private String userId;

    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;

    /** Null until this device completes its first sensitive authentication. */
    @Column(name = "last_sensitive_auth_at")
    private Instant lastSensitiveAuthAt;

    protected Device() {
    }

    public Device(String deviceId, String userId, Instant registeredAt) {
        this.deviceId = deviceId;
        this.userId = userId;
        this.registeredAt = registeredAt;
    }

    public void recordSensitiveAuthentication(Instant authenticatedAt) {
        this.lastSensitiveAuthAt = authenticatedAt;
    }
}

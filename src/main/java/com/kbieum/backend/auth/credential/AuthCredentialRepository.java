package com.kbieum.backend.auth.credential;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AuthCredentialRepository extends JpaRepository<AuthCredential, String> {
    Optional<AuthCredential> findByUserIdAndDeviceIdAndCredentialType(
            String userId, String deviceId, CredentialType credentialType);
}

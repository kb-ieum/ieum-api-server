package com.kbieum.backend.auth.credential;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthCredentialRepository extends JpaRepository<AuthCredential, String> {
    List<AuthCredential> findAllByUserIdAndDeviceIdAndCredentialType(
            String userId, String deviceId, CredentialType credentialType);
}

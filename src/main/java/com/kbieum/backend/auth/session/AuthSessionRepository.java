package com.kbieum.backend.auth.session;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
    List<AuthSession> findAllByRefreshTokenHash(String refreshTokenHash);
    List<AuthSession> findAllByAccessTokenHash(String accessTokenHash);
}

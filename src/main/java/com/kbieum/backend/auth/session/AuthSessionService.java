package com.kbieum.backend.auth.session;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 원문 토큰을 한 번만 반환하고 DB에는 SHA-256 해시만 저장한다. */
@Service
public class AuthSessionService {

    private final AuthSessionRepository sessionRepository;
    private final AuthSessionProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthSessionService(AuthSessionRepository sessionRepository,
                              AuthSessionProperties properties,
                              Clock clock) {
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public IssuedSession issue(String userId, String deviceId) {
        Instant issuedAt = clock.instant();
        Instant accessExpiresAt = issuedAt.plus(properties.accessTokenTtl());
        Instant refreshExpiresAt = issuedAt.plus(properties.refreshTokenTtl());
        String sessionId = newId("as_");

        String accessToken = Jwts.builder()
                .subject(userId)
                .claim("session_id", sessionId)
                .claim("device_id", deviceId)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(accessExpiresAt))
                .signWith(signingKey())
                .compact();
        String refreshToken = randomToken();

        sessionRepository.save(new AuthSession(
                sessionId, userId, deviceId, hash(accessToken), hash(refreshToken),
                issuedAt, refreshExpiresAt));

        return new IssuedSession(accessToken, refreshToken, properties.accessTokenTtl());
    }

    /** Refresh Token을 한 번만 사용하고 기존 세션 폐기와 새 세션 발급을 함께 처리한다. */
    @Transactional
    public IssuedSession refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "refresh_token이 필요합니다");
        }
        String tokenHash = hash(refreshToken);
        AuthSession session = sessionRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> new ApiException(ErrorCode.SESSION_EXPIRED, "유효하지 않은 Refresh Token입니다"));
        if (!constantTimeEquals(session.getRefreshTokenHash(), tokenHash)
                || session.getRevokedAt() != null
                || !clock.instant().isBefore(session.getExpiresAt())) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "만료되거나 폐기된 로그인 세션입니다");
        }
        session.revoke(clock.instant());
        return issue(session.getUserId(), session.getDeviceId());
    }

    /** JWT 필터 적용 전 로그아웃 엔드포인트가 현재 Access Token 세션을 직접 폐기할 때 사용한다. */
    @Transactional
    public void logout(String accessToken, String deviceId) {
        authenticate(accessToken, deviceId);
        AuthSession session = sessionRepository.findByAccessTokenHash(hash(accessToken))
                .orElseThrow(() -> new ApiException(ErrorCode.SESSION_EXPIRED, "로그인 세션이 없습니다"));
        session.revoke(clock.instant());
    }

    /** JWT 자체와 DB 세션, 요청 기기를 모두 대조한다. */
    public AuthenticatedUser authenticate(String accessToken, String requestDeviceId) {
        if (requestDeviceId == null || requestDeviceId.isBlank()) {
            throw new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "X-Device-Id가 필요합니다");
        }
        if (accessToken == null || accessToken.isBlank()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Access Token이 없습니다");
        }

        final io.jsonwebtoken.Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(accessToken)
                    .getPayload();
        } catch (ExpiredJwtException exception) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "Access Token이 만료됐습니다");
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "유효하지 않은 Access Token입니다");
        }

        String userId = claims.getSubject();
        String sessionId = claims.get("session_id", String.class);
        String tokenDeviceId = claims.get("device_id", String.class);
        if (userId == null || sessionId == null || tokenDeviceId == null) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Access Token 필수 정보가 없습니다");
        }
        if (!requestDeviceId.equals(tokenDeviceId)) {
            throw new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "등록된 기기와 요청 기기가 다릅니다");
        }

        AuthSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ApiException(ErrorCode.SESSION_EXPIRED, "로그인 세션이 없습니다"));
        if (session.getRevokedAt() != null || !session.getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "유효하지 않은 로그인 세션입니다");
        }
        if (!session.getDeviceId().equals(requestDeviceId)) {
            throw new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "등록된 기기와 요청 기기가 다릅니다");
        }
        if (!constantTimeEquals(session.getAccessTokenHash(), hash(accessToken))) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "로그인 세션의 Access Token과 일치하지 않습니다");
        }

        return new AuthenticatedUser(userId, requestDeviceId);
    }

    private SecretKey signingKey() {
        String secret = properties.jwtSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET은 32바이트 이상이어야 합니다");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("JVM이 SHA-256을 지원하지 않습니다", ex);
        }
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    public record IssuedSession(String accessToken, String refreshToken, java.time.Duration accessExpiresIn) {
    }
}

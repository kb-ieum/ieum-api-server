package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.*;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.*;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.time.Clock;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BiometricService {
    private final AuthCredentialRepository credentialRepository;
    private final DeviceRepository deviceRepository;
    private final AuthSessionService sessionService;
    private final BiometricChallengeStore challengeStore;
    private final Clock clock;

    @Transactional
    public AuthCredential register(String authorization, String deviceId, BiometricRegisterRequest request) {
        requireDevice(deviceId);
        if (request == null || !"ES256".equals(request.algorithm()))
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "algorithm은 ES256이어야 합니다");
        ECPublicKey key = parseP256Key(request.publicKey());
        String normalizedKey = Base64.getUrlEncoder().withoutPadding().encodeToString(key.getEncoded());
        AuthenticatedUser user = sessionService.authenticate(bearerToken(authorization), deviceId.trim());
        AuthCredential existing = credentialRepository.findByUserIdAndDeviceIdAndCredentialType(
                user.userId(), user.deviceId(), CredentialType.BIOMETRIC).orElse(null);
        if (existing != null) {
            existing.replaceBiometricPublicKey(normalizedKey);
            return existing;
        }
        return credentialRepository.save(AuthCredential.biometric(newId(), user.userId(), user.deviceId(),
                normalizedKey, clock.instant()));
    }

    @Transactional
    public void unregister(String authorization, String deviceId) {
        requireDevice(deviceId);
        AuthenticatedUser user = sessionService.authenticate(bearerToken(authorization), deviceId.trim());
        credentialRepository.findByUserIdAndDeviceIdAndCredentialType(
                user.userId(), user.deviceId(), CredentialType.BIOMETRIC).ifPresent(credentialRepository::delete);
    }

    @Transactional(readOnly = true)
    public BiometricChallengeStore.IssuedChallenge issueChallenge(
            String authorization, String deviceId, BiometricChallengePurpose purpose) {
        return issueChallenge(authorization, deviceId, purpose, null);
    }

    @Transactional(readOnly = true)
    public BiometricChallengeStore.IssuedChallenge issueChallenge(
            String authorization, String deviceId, BiometricChallengePurpose purpose,
            String actionProgressId) {
        requireDevice(deviceId);
        if (purpose == null)
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "purpose가 필요합니다");
        if (purpose == BiometricChallengePurpose.SELF_AUTH && blank(actionProgressId))
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "SELF_AUTH에는 action_progress_id가 필요합니다");
        if (purpose != BiometricChallengePurpose.SELF_AUTH && !blank(actionProgressId))
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "action_progress_id는 SELF_AUTH에만 사용할 수 있습니다");
        Device device;
        if (purpose == BiometricChallengePurpose.LOGIN) {
            device = deviceRepository.findById(deviceId.trim())
                    .orElseThrow(() -> new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "등록되지 않은 기기입니다"));
        } else {
            AuthenticatedUser user = sessionService.authenticate(bearerToken(authorization), deviceId.trim());
            device = deviceRepository.findByDeviceIdAndUserId(user.deviceId(), user.userId())
                    .orElseThrow(() -> new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "사용자의 기기가 아닙니다"));
        }
        credentialRepository.findByUserIdAndDeviceIdAndCredentialType(
                device.getUserId(), device.getDeviceId(), CredentialType.BIOMETRIC)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "등록된 생체 인증 정보가 없습니다"));
        return challengeStore.issue(device.getUserId(), device.getDeviceId(), purpose, actionProgressId);
    }

    @Transactional
    public AuthSessionService.IssuedSession login(String deviceId, BiometricLoginRequest request) {
        requireDevice(deviceId);
        if (request == null || blank(request.challengeId()) || blank(request.signature()))
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "challenge_id와 signature가 필요합니다");
        BiometricChallengeStore.Entry challenge = challengeStore.consume(request.challengeId())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 challenge입니다"));
        if (challenge.purpose() != BiometricChallengePurpose.LOGIN)
            throw new ApiException(ErrorCode.AUTH_FAILED, "로그인 목적의 challenge가 아닙니다");
        if (!challenge.deviceId().equals(deviceId.trim()))
            throw new ApiException(ErrorCode.AUTH_FAILED, "다른 기기의 challenge입니다");
        AuthCredential credential = credentialRepository.findByUserIdAndDeviceIdAndCredentialType(
                challenge.userId(), challenge.deviceId(), CredentialType.BIOMETRIC)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "등록된 생체 인증 정보가 없습니다"));
        if (!verifySignature(credential.getCredentialKey(), challenge.bytes(), request.signature()))
            throw new ApiException(ErrorCode.AUTH_FAILED, "생체 인증 서명이 올바르지 않습니다");
        credential.recordUsage(clock.instant());
        return sessionService.issue(challenge.userId(), challenge.deviceId());
    }

    private static ECPublicKey parseP256Key(String encoded) {
        try {
            if (blank(encoded) || encoded.contains("=")) throw new IllegalArgumentException();
            PublicKey key = KeyFactory.getInstance("EC").generatePublic(
                    new X509EncodedKeySpec(Base64.getUrlDecoder().decode(encoded)));
            if (!(key instanceof ECPublicKey ec) || ec.getParams().getCurve().getField().getFieldSize() != 256)
                throw new IllegalArgumentException();
            return ec;
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "공개키는 P-256 X.509 Base64URL 형식이어야 합니다");
        }
    }

    static boolean verifySignature(String publicKey, byte[] challenge, String encodedSignature) {
        try {
            if (encodedSignature.contains("=")) return false;
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(parseP256Key(publicKey));
            verifier.update(challenge);
            return verifier.verify(Base64.getUrlDecoder().decode(encodedSignature));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            return false;
        }
    }

    private static void requireDevice(String deviceId) {
        if (blank(deviceId)) throw new ApiException(ErrorCode.VALIDATION_ERROR, "X-Device-Id가 필요합니다");
    }
    private static String bearerToken(String value) {
        if (value == null || !value.startsWith("Bearer ") || blank(value.substring(7)))
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        return value.substring(7).trim();
    }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static String newId() { return "cr_" + UUID.randomUUID().toString().replace("-", ""); }
}

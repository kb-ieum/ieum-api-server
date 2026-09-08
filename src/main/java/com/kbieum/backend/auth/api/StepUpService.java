package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.gate.GateProperties;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StepUpService {
    private static final Pattern PIN_PATTERN = Pattern.compile("^[0-9]{4}$");

    private final AuthSessionService sessionService;
    private final DeviceRepository deviceRepository;
    private final AuthCredentialRepository credentialRepository;
    private final BiometricChallengeStore challengeStore;
    private final BCryptPasswordEncoder passwordEncoder;
    private final GateProperties gateProperties;
    private final Clock clock;

    @Transactional
    public StepUpResponse verify(String authorization, String deviceId, StepUpRequest request) {
        if (request == null || request.method() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "method가 필요합니다");
        }
        AuthenticatedUser authenticated = sessionService.authenticate(bearerToken(authorization), deviceId);
        Device device = deviceRepository.findByDeviceIdAndUserId(authenticated.deviceId(), authenticated.userId())
                .orElseThrow(() -> new ApiException(ErrorCode.DEVICE_NOT_REGISTERED,
                        "사용자에게 등록된 기기가 아닙니다"));
        AuthCredential credential = switch (request.method()) {
            case PIN -> verifyPin(authenticated, request.pin());
            case BIOMETRIC -> verifyBiometric(authenticated, request.challengeId(), request.signature());
        };
        Instant verifiedAt = clock.instant();
        credential.recordUsage(verifiedAt);
        device.recordSensitiveAuthentication(verifiedAt);
        return new StepUpResponse(verifiedAt, gateProperties.sensitiveAuthSec());
    }

    private AuthCredential verifyPin(AuthenticatedUser user, String pin) {
        if (pin == null || !PIN_PATTERN.matcher(pin).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "PIN은 숫자 4자리여야 합니다");
        }
        AuthCredential credential = credential(user, CredentialType.PIN);
        if (!passwordEncoder.matches(pin, credential.getCredentialKey())) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다");
        }
        return credential;
    }

    private AuthCredential verifyBiometric(AuthenticatedUser user, String challengeId, String signature) {
        if (challengeId == null || challengeId.isBlank() || signature == null || signature.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "challenge_id와 signature가 필요합니다");
        }
        BiometricChallengeStore.Entry challenge = challengeStore.consume(challengeId)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 challenge입니다"));
        if (challenge.purpose() != BiometricChallengePurpose.STEP_UP
                || !challenge.userId().equals(user.userId())
                || !challenge.deviceId().equals(user.deviceId())) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "Step-up 요청과 일치하지 않는 challenge입니다");
        }
        AuthCredential credential = credential(user, CredentialType.BIOMETRIC);
        if (!BiometricService.verifySignature(credential.getCredentialKey(), challenge.bytes(), signature)) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "생체 인증 서명이 올바르지 않습니다");
        }
        return credential;
    }

    private AuthCredential credential(AuthenticatedUser user, CredentialType type) {
        return credentialRepository.findByUserIdAndDeviceIdAndCredentialType(
                        user.userId(), user.deviceId(), type)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "등록된 인증 정보가 없습니다"));
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }
}

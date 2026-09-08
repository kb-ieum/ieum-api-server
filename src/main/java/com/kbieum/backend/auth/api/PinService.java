package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountLinkedPort;
import java.time.Clock;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PinService {
    private static final Pattern PIN_PATTERN = Pattern.compile("^[0-9]{4}$");

    private final AuthCredentialRepository credentialRepository;
    private final DeviceRepository deviceRepository;
    private final AuthSessionService sessionService;
    private final AccountLinkedPort accountLinkedPort;
    private final BCryptPasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional
    public AuthCredential register(String authorization, String deviceId, PinRequest request) {
        String pin = validateRequest(deviceId, request);
        AuthenticatedUser user = sessionService.authenticate(bearerToken(authorization), deviceId.trim());
        if (credentialRepository.findByDeviceIdAndCredentialType(deviceId.trim(), CredentialType.PIN).isPresent()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "이미 PIN이 등록된 기기입니다");
        }
        return credentialRepository.save(AuthCredential.pin(
                newId(), user.userId(), user.deviceId(), passwordEncoder.encode(pin), clock.instant()));
    }

    @Transactional
    public LoginResult login(String deviceId, PinRequest request) {
        String pin = validateRequest(deviceId, request);
        String normalizedDeviceId = deviceId.trim();
        Device device = deviceRepository.findById(normalizedDeviceId)
                .orElseThrow(() -> new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "등록되지 않은 기기입니다"));
        AuthCredential credential = credentialRepository
                .findByUserIdAndDeviceIdAndCredentialType(device.getUserId(), normalizedDeviceId, CredentialType.PIN)
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "등록된 PIN이 없습니다"));
        if (!passwordEncoder.matches(pin, credential.getCredentialKey())) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다");
        }
        credential.recordUsage(clock.instant());
        AuthSessionService.IssuedSession session = sessionService.issue(device.getUserId(), normalizedDeviceId);
        return new LoginResult(session, accountLinkedPort.isLinked(device.getUserId()));
    }

    private static String validateRequest(String deviceId, PinRequest request) {
        if (deviceId == null || deviceId.isBlank() || request == null
                || request.pin() == null || !PIN_PATTERN.matcher(request.pin()).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "PIN은 숫자 4자리이며 X-Device-Id가 필요합니다");
        }
        return request.pin();
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }

    private static String newId() {
        return "cr_" + UUID.randomUUID().toString().replace("-", "");
    }
}

package com.kbieum.backend.auth.gate;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AuthGatePort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AuthGateAdapter implements AuthGatePort {
    private final DeviceRepository deviceRepository;
    private final GateProperties properties;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public boolean isFresh(String userId, String deviceId) {
        return deviceRepository.findByDeviceIdAndUserId(deviceId, userId)
                .map(Device::getLastSensitiveAuthAt)
                .map(last -> clock.instant().isBefore(last.plus(validity())))
                .orElse(false);
    }

    @Override
    @Transactional
    public void touch(String userId, String deviceId) {
        Device device = deviceRepository.findByDeviceIdAndUserId(deviceId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.DEVICE_NOT_REGISTERED,
                        "사용자에게 등록된 기기가 아닙니다"));
        device.recordSensitiveAuthentication(clock.instant());
    }

    public void requireFresh(String userId, String deviceId) {
        if (!isFresh(userId, deviceId)) {
            throw new ApiException(ErrorCode.REAUTH_REQUIRED, "최근 본인인증이 필요합니다");
        }
    }

    private Duration validity() {
        return Duration.ofSeconds(properties.sensitiveAuthSec());
    }
}

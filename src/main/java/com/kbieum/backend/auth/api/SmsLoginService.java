package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountLinkedPort;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SmsLoginService {
    private final TicketStore ticketStore;
    private final UserRepository userRepository;
    private final DeviceRepository deviceRepository;
    private final AuthSessionService sessionService;
    private final AccountLinkedPort accountLinkedPort;
    private final Clock clock;

    @Transactional
    public LoginResult login(String deviceId, SmsLoginRequest request) {
        if (deviceId == null || deviceId.isBlank() || request == null
                || request.ticket() == null || request.ticket().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "ticket·X-Device-Id가 모두 필요합니다");
        }
        TicketStore.Entry ticket = ticketStore.consume(request.ticket())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 인증 ticket입니다"));
        if (ticket.purpose() != OtpPurpose.LOGIN) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "로그인용 인증 ticket이 아닙니다");
        }
        User user = userRepository.findByPhoneNumber(ticket.phoneNumber())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "가입된 사용자가 없습니다"));
        String normalizedDeviceId = deviceId.trim();
        Device device = deviceRepository.findById(normalizedDeviceId).orElse(null);
        if (device == null) {
            deviceRepository.save(new Device(normalizedDeviceId, user.getUserId(), clock.instant()));
        } else if (!device.getUserId().equals(user.getUserId())) {
            throw new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "다른 사용자에게 등록된 기기입니다");
        }
        AuthSessionService.IssuedSession session = sessionService.issue(user.getUserId(), normalizedDeviceId);
        return new LoginResult(session, accountLinkedPort.isLinked(user.getUserId()));
    }
}

package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.sms.OtpPurpose;
import com.kbieum.backend.auth.sms.TicketStore;
import com.kbieum.backend.auth.user.Address;
import com.kbieum.backend.auth.user.AddressRepository;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.auth.user.MockGeoLocation;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SMS로 확인한 전화번호와 회원가입 프로필을 하나의 트랜잭션으로 저장한다. */
@Service
public class SignupService {

    private final TicketStore ticketStore;
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final DeviceRepository deviceRepository;
    private final AuthSessionService sessionService;
    private final Clock clock;
    private final MockGeoLocation mockGeoLocation;

    public SignupService(TicketStore ticketStore, UserRepository userRepository,
                         AddressRepository addressRepository, DeviceRepository deviceRepository,
                         AuthSessionService sessionService, Clock clock, MockGeoLocation mockGeoLocation) {
        this.ticketStore = ticketStore;
        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.deviceRepository = deviceRepository;
        this.sessionService = sessionService;
        this.clock = clock;
        this.mockGeoLocation = mockGeoLocation;
    }

    @Transactional
    public SignupResult signup(String deviceId, SignupRequest request) {
        validate(deviceId, request);
        TicketStore.Entry ticket = ticketStore.consume(request.ticket())
                .orElseThrow(() -> new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 인증 ticket입니다"));
        if (ticket.purpose() != OtpPurpose.SIGNUP) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "회원가입용 인증 ticket이 아닙니다");
        }
        if (userRepository.findByPhoneNumber(ticket.phoneNumber()).isPresent()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "이미 가입된 전화번호입니다");
        }

        Instant now = clock.instant();
        String addressId = newId("ad_");
        String userId = newId("us_");
        Address address = new Address(addressId, request.homeAddress().trim());
        address.recordCoordinates(mockGeoLocation.lat(), mockGeoLocation.lng());
        addressRepository.save(address);
        userRepository.save(new User(userId, ticket.phoneNumber(), request.name().trim(), now, addressId));
        deviceRepository.save(new Device(deviceId.trim(), userId, now));
        AuthSessionService.IssuedSession session = sessionService.issue(userId, deviceId.trim());
        return new SignupResult(userId, session);
    }

    private static void validate(String deviceId, SignupRequest request) {
        if (request == null || isBlank(request.ticket()) || isBlank(request.name())
                || isBlank(request.homeAddress()) || isBlank(deviceId)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "ticket·name·home_address·X-Device-Id가 모두 필요합니다");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    public record SignupResult(String userId, AuthSessionService.IssuedSession session) {
    }
}

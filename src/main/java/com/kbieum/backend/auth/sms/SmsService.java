package com.kbieum.backend.auth.sms;

import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * {@code POST /auth/sms/send} · {@code POST /auth/sms/verify}의 실제 로직 —
 * ieum-spec/shared/04-endpoints.md 1-1절, docs/backend/05-auth.md 6절.
 *
 * <p>같은 {@code auth} 모듈 안이므로 {@link UserRepository}를 직접 쓴다(R1은 모듈 간
 * 수평 의존 금지이지 auth 내부 패키지 간 참조를 막지 않는다) — {@code account_exists} 계산에
 * 쓰인다.
 */
@Slf4j
@Service
class SmsService {

    /** 명세에 정확한 형식이 없어 최소한의 형식만 본다 — 한국 휴대폰 번호(01x + 8~9자리). */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^01[0-9]{8,9}$");

    private final OtpStore otpStore;
    private final TicketStore ticketStore;
    private final SolapiClient solapiClient;
    private final SmsProperties properties;
    private final UserRepository userRepository;
    private final Clock clock;

    SmsService(OtpStore otpStore, TicketStore ticketStore, SolapiClient solapiClient, SmsProperties properties,
               UserRepository userRepository, Clock clock) {
        this.otpStore = otpStore;
        this.ticketStore = ticketStore;
        this.solapiClient = solapiClient;
        this.properties = properties;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    SendResult send(String phoneNumber, OtpPurpose purpose) {
        if (purpose == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "purpose가 없습니다");
        }
        if (phoneNumber == null || !PHONE_PATTERN.matcher(phoneNumber).matches()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "전화번호 형식이 올바르지 않습니다");
        }

        OtpStore.IssuedCode issued = otpStore.issue(phoneNumber, purpose);

        if (properties.bypassActive()) {
            log.debug("SMS bypass 활성 — 실제 발송 생략: phone={} purpose={}", phoneNumber, purpose);
        } else {
            solapiClient.send(phoneNumber, "[이음] 인증번호는 " + issued.code() + "입니다.");
        }

        return new SendResult(Instant.now(clock), issued.expiresIn(), issued.resendAfter());
    }

    VerifyResult verify(String phoneNumber, OtpPurpose purpose, String submittedCode) {
        if (phoneNumber == null || purpose == null || submittedCode == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "phone_number·purpose·code가 모두 필요합니다");
        }

        boolean verified = (properties.bypassActive() && properties.bypassCode().equals(submittedCode))
                || otpStore.verify(phoneNumber, purpose, submittedCode);

        if (!verified) {
            throw new ApiException(ErrorCode.AUTH_FAILED, "인증번호가 올바르지 않습니다");
        }

        String ticket = ticketStore.issue(phoneNumber, purpose);
        boolean accountExists = userRepository.findByPhoneNumber(phoneNumber).isPresent();
        return new VerifyResult(ticket, ticketStore.ticketTtl(), accountExists);
    }

    record SendResult(Instant sentAt, Duration expiresIn, Duration resendAfter) {
    }

    record VerifyResult(String ticket, Duration expiresIn, boolean accountExists) {
    }
}

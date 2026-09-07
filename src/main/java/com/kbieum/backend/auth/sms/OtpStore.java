package com.kbieum.backend.auth.sms;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 인증번호 생성·보관·검증. {@code auth.sms}는 소유 테이블이 없다 — OTP는 인메모리로만
 * 존재한다(docs/backend/05-auth.md 6절). {@code SessionStore}와 같은 구조:
 * {@code ConcurrentHashMap} + 생성자로 받는 {@link Clock}으로 만료를 결정적으로 테스트한다.
 *
 * <p>★ <b>재입력 실패는 횟수를 세지 않는다</b>(NFR-ACC-01) — {@link #verify}가 실패해도
 * 엔트리를 지우지 않아 만료 전까지 몇 번이든 다시 시도할 수 있다.
 */
@Component
class OtpStore {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final Map<Key, Entry> entries = new ConcurrentHashMap<>();
    private final Duration codeTtl;
    private final Duration resendAfter;
    private final Clock clock;

    OtpStore(SmsProperties properties, Clock clock) {
        this.codeTtl = properties.codeTtl();
        this.resendAfter = Duration.ofSeconds(properties.resendAfterSec());
        this.clock = clock;
    }

    /**
     * 새 인증번호를 생성해 저장한다.
     *
     * @throws ApiException {@code VALIDATION_ERROR} — 재발송 대기 시간이 아직 안 지났다.
     *                      클라이언트가 재발송 버튼을 너무 일찍 다시 눌렀다는 뜻이라, 새 에러
     *                      코드를 만드는 대신 기존 분류(클라이언트 버그)를 그대로 쓴다.
     */
    IssuedCode issue(String phoneNumber, OtpPurpose purpose) {
        Key key = new Key(phoneNumber, purpose);
        Instant now = clock.instant();
        Entry existing = entries.get(key);
        if (existing != null) {
            Instant resendAllowedAt = existing.lastSentAt().plus(resendAfter);
            if (now.isBefore(resendAllowedAt)) {
                long remaining = Duration.between(now, resendAllowedAt).toSeconds() + 1;
                throw new ApiException(ErrorCode.VALIDATION_ERROR,
                        "재발송 대기 시간이 지나지 않았습니다", Map.of("retry_after_sec", remaining));
            }
        }
        String code = generateCode();
        entries.put(key, new Entry(code, now, now.plus(codeTtl)));
        return new IssuedCode(code, codeTtl, resendAfter);
    }

    /**
     * @return 코드가 맞고 만료 전이면 true. 틀렸거나 애초에 발송 이력이 없어도 엔트리를
     * 남겨둔 채 false만 돌려준다(무제한 재시도). 맞았을 때만 엔트리를 지워 재사용을 막는다.
     */
    boolean verify(String phoneNumber, OtpPurpose purpose, String submittedCode) {
        Key key = new Key(phoneNumber, purpose);
        Entry entry = entries.get(key);
        if (entry == null || clock.instant().isAfter(entry.expiresAt())) {
            return false;
        }
        if (!entry.code().equals(submittedCode)) {
            return false;
        }
        entries.remove(key, entry);
        return true;
    }

    private static String generateCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private record Key(String phoneNumber, OtpPurpose purpose) {
    }

    private record Entry(String code, Instant lastSentAt, Instant expiresAt) {
    }

    record IssuedCode(String code, Duration expiresIn, Duration resendAfter) {
    }
}

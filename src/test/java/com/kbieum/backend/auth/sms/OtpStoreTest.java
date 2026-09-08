package com.kbieum.backend.auth.sms;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * ieum-spec/shared/07-constants.md 7절: 인증번호 유효시간 3분, 재발송 대기 30초, 재입력 횟수 제한 없음.
 */
class OtpStoreTest {

    private static final SmsProperties PROPERTIES = new SmsProperties(
            "0212345678", "key", "secret", Duration.ofMinutes(3), 30, Duration.ofSeconds(5), "");

    @Test
    void 발급한_코드로_검증하면_성공하고_재사용은_막는다() {
        OtpStore store = new OtpStore(PROPERTIES, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        OtpStore.IssuedCode issued = store.issue("01011110001", OtpPurpose.SIGNUP);

        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, issued.code())).isTrue();
        // 같은 코드로 다시 검증하면 이미 소비되어 실패한다.
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, issued.code())).isFalse();
    }

    @Test
    void 틀린_코드는_재시도_횟수와_무관하게_계속_실패하되_엔트리는_남는다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        OtpStore store = new OtpStore(PROPERTIES, clock);
        OtpStore.IssuedCode issued = store.issue("01011110001", OtpPurpose.SIGNUP);

        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, "000000")).isFalse();
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, "111111")).isFalse();
        // 무제한 재시도 — 여전히 맞는 코드로는 성공한다.
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, issued.code())).isTrue();
    }

    @Test
    void 유효시간이_지나면_맞는_코드도_실패한다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        OtpStore store = new OtpStore(PROPERTIES, clock);
        OtpStore.IssuedCode issued = store.issue("01011110001", OtpPurpose.SIGNUP);

        clock.advance(Duration.ofMinutes(3).plusSeconds(1));

        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, issued.code())).isFalse();
    }

    @Test
    void 재발송_대기시간_전에_다시_발급하면_VALIDATION_ERROR다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        OtpStore store = new OtpStore(PROPERTIES, clock);
        store.issue("01011110001", OtpPurpose.SIGNUP);

        clock.advance(Duration.ofSeconds(29));

        assertThatThrownBy(() -> store.issue("01011110001", OtpPurpose.SIGNUP))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void 재발송_대기시간이_지나면_새_코드를_발급한다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        OtpStore store = new OtpStore(PROPERTIES, clock);
        OtpStore.IssuedCode first = store.issue("01011110001", OtpPurpose.SIGNUP);

        clock.advance(Duration.ofSeconds(31));
        OtpStore.IssuedCode second = store.issue("01011110001", OtpPurpose.SIGNUP);

        // 새로 발급됐으니 첫 코드는 더 이상 통하지 않는다.
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, first.code())).isFalse();
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, second.code())).isTrue();
    }

    @Test
    void 목적이_다르면_같은_전화번호라도_별개로_취급한다() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        OtpStore store = new OtpStore(PROPERTIES, clock);
        OtpStore.IssuedCode signup = store.issue("01011110001", OtpPurpose.SIGNUP);
        store.issue("01011110001", OtpPurpose.LOGIN);

        assertThat(store.verify("01011110001", OtpPurpose.LOGIN, signup.code())).isFalse();
        assertThat(store.verify("01011110001", OtpPurpose.SIGNUP, signup.code())).isTrue();
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;

        MutableClock(Instant start) {
            this.now = new AtomicReference<>(start);
        }

        void advance(Duration duration) {
            now.updateAndGet(instant -> instant.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }
}

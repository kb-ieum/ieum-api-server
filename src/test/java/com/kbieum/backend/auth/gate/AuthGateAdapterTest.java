package com.kbieum.backend.auth.gate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class AuthGateAdapterTest {
    private final DeviceRepository devices = mock(DeviceRepository.class);
    private final MutableClock clock = new MutableClock(Instant.parse("2026-09-08T00:00:00Z"));
    private final AuthGateAdapter gate = new AuthGateAdapter(devices, new GateProperties(300), clock);

    @Test
    void 인증시각이_없거나_사용자기기가_아니면_통과하지_못한다() {
        when(devices.findByDeviceIdAndUserId("dev_1", "us_1"))
                .thenReturn(Optional.of(new Device("dev_1", "us_1", clock.instant())));

        assertThat(gate.isFresh("us_1", "dev_1")).isFalse();
        assertThat(gate.isFresh("us_other", "dev_1")).isFalse();
    }

    @Test
    void 인증후_5분_미만만_유효하다() {
        Device device = new Device("dev_1", "us_1", clock.instant());
        device.recordSensitiveAuthentication(clock.instant());
        when(devices.findByDeviceIdAndUserId("dev_1", "us_1")).thenReturn(Optional.of(device));

        clock.advance(Duration.ofSeconds(299));
        assertThat(gate.isFresh("us_1", "dev_1")).isTrue();
        clock.advance(Duration.ofSeconds(1));
        assertThat(gate.isFresh("us_1", "dev_1")).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(gate.isFresh("us_1", "dev_1")).isFalse();
    }

    @Test
    void 유효하지_않으면_REAUTH_REQUIRED를_반환한다() {
        assertThatThrownBy(() -> gate.requireFresh("us_1", "dev_1"))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.REAUTH_REQUIRED));
    }

    @Test
    void touch는_등록된_사용자기기의_인증시각을_갱신한다() {
        Device device = new Device("dev_1", "us_1", clock.instant());
        when(devices.findByDeviceIdAndUserId("dev_1", "us_1")).thenReturn(Optional.of(device));

        gate.touch("us_1", "dev_1");

        assertThat(device.getLastSensitiveAuthAt()).isEqualTo(clock.instant());
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        private MutableClock(Instant now) { this.now = new AtomicReference<>(now); }
        private void advance(Duration duration) { now.updateAndGet(value -> value.plus(duration)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    }
}

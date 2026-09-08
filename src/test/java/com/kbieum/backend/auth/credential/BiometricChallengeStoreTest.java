package com.kbieum.backend.auth.credential;

import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class BiometricChallengeStoreTest {
    @Test
    void challenge는_32바이트이고_60초부터_만료되며_한번만_소비된다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-09-08T00:00:00Z"));
        var store = new BiometricChallengeStore(new BiometricProperties(Duration.ofSeconds(60)), clock);
        var first = store.issue("us_1", "dev_1", BiometricChallengePurpose.STEP_UP);
        assertThat(java.util.Base64.getUrlDecoder().decode(first.challenge())).hasSize(32);
        assertThat(first.expiresIn()).isEqualTo(Duration.ofSeconds(60));
        assertThat(first.challengeId()).startsWith("ch_");
        assertThat(store.consume(first.challengeId())).get()
                .extracting(BiometricChallengeStore.Entry::purpose)
                .isEqualTo(BiometricChallengePurpose.STEP_UP);
        assertThat(store.consume(first.challengeId())).isEmpty();
        var expired = store.issue("us_1", "dev_1", BiometricChallengePurpose.LOGIN);
        clock.advance(Duration.ofSeconds(60));
        assertThat(store.consume(expired.challengeId())).isEmpty();
    }
    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        MutableClock(Instant now) { this.now = new AtomicReference<>(now); }
        void advance(Duration duration) { now.updateAndGet(value -> value.plus(duration)); }
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return this; }
        public Instant instant() { return now.get(); }
    }
}

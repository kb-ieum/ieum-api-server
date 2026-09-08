package com.kbieum.backend.auth.sms;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** ieum-spec/shared/07-constants.md 7절: {@code ticket} 유효시간 300초. */
class TicketStoreTest {

    private static final TicketProperties PROPERTIES = new TicketProperties(Duration.ofSeconds(300));

    @Test
    void 발급한_ticket으로_전화번호와_목적을_되찾는다() {
        TicketStore store = new TicketStore(PROPERTIES, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        String ticket = store.issue("01011110001", OtpPurpose.SIGNUP);

        assertThat(ticket).startsWith("tk_");
        TicketStore.Entry entry = store.consume(ticket).orElseThrow();
        assertThat(entry.phoneNumber()).isEqualTo("01011110001");
        assertThat(entry.purpose()).isEqualTo(OtpPurpose.SIGNUP);
        assertThat(store.consume(ticket)).isEmpty();
    }

    @Test
    void 존재하지_않는_ticket은_빈_값이다() {
        TicketStore store = new TicketStore(PROPERTIES, Clock.systemUTC());

        assertThat(store.consume("tk_no_such_ticket")).isEmpty();
    }

    @Test
    void 유효시간이_지나면_조회되지_않는다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TicketStore store = new TicketStore(PROPERTIES, clock);
        String ticket = store.issue("01011110001", OtpPurpose.SIGNUP);

        clock.advance(Duration.ofSeconds(300));

        assertThat(store.consume(ticket)).isEmpty();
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

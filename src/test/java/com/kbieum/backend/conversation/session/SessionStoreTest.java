package com.kbieum.backend.conversation.session;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이슈 #2 완료 조건: "세션 객체가 docs/backend/03-database.md 7절 스키마대로
 * 생성/조회/TTL 만료됨"을 검증한다. 실시간을 기다리지 않도록 {@link Clock}을 직접 돌려
 * 30분 유휴 TTL을 결정적으로 재현한다.
 */
class SessionStoreTest {

    private static final Duration TTL = Duration.ofMinutes(30);

    @Test
    void 세션을_만들면_바로_조회된다() {
        SessionStore store = new SessionStore(TTL, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

        Session created = store.create("us_1");

        Optional<Session> found = store.find(created.getSessionId());
        assertThat(found).isPresent();
        assertThat(found.get().getSessionId()).isEqualTo(created.getSessionId());
        assertThat(found.get().getUserId()).isEqualTo("us_1");
        assertThat(found.get().getStatus()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(found.get().getIdleTimeoutMinutes()).isEqualTo(30);
        assertThat(found.get().getTaskQueue()).isEmpty();
        assertThat(found.get().getRealtimeSignals()).isEqualTo(RealtimeSignals.zero());
    }

    @Test
    void 존재하지_않는_세션_조회는_빈_값이다() {
        SessionStore store = new SessionStore(TTL, Clock.systemUTC());

        assertThat(store.find("cs_no_such_session")).isEmpty();
    }

    @Test
    void 유휴_TTL을_넘기면_조회되지_않는다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        SessionStore store = new SessionStore(TTL, clock);
        Session session = store.create("us_1");

        clock.advance(TTL.plusSeconds(1));

        assertThat(store.find(session.getSessionId())).isEmpty();
    }

    @Test
    void TTL_이내에_조회하면_유휴시간이_갱신된다() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        SessionStore store = new SessionStore(TTL, clock);
        Session session = store.create("us_1");

        // 29분 뒤 조회 — 활동으로 카운트되어 TTL이 그 시점부터 다시 30분 확보된다.
        clock.advance(Duration.ofMinutes(29));
        assertThat(store.find(session.getSessionId())).isPresent();

        clock.advance(Duration.ofMinutes(29));
        assertThat(store.find(session.getSessionId())).isPresent();
    }

    @Test
    void 세션을_종료하면_더_이상_조회되지_않는다() {
        SessionStore store = new SessionStore(TTL, Clock.systemUTC());
        Session session = store.create("us_1");

        store.end(session.getSessionId());

        assertThat(session.getStatus()).isEqualTo(SessionStatus.ENDED);
        assertThat(store.find(session.getSessionId())).isEmpty();
    }

    /** 테스트에서 시각을 임의로 앞당길 수 있는 {@link Clock}. */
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

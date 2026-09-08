package com.kbieum.backend.conversation.session;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * {@code ConcurrentHashMap<sessionId, Session>} + 유휴 TTL({@code app.session.ttl}, 기본 30분).
 * docs/backend/03-database.md 7절.
 *
 * <p>⚠️ 세션이 인메모리이므로 <b>앱 인스턴스는 1개로 고정한다</b>(CLAUDE.md 절대 규칙).
 * 스케일아웃하려면 Redis로 빼야 한다 — 실 서비스 과제.
 */
@Slf4j
@Component
public class SessionStore {

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Duration ttl;
    private final Clock clock;
    private final ScheduledExecutorService evictor = Executors.newSingleThreadScheduledExecutor(
            runnable -> {
                Thread thread = new Thread(runnable, "session-ttl-evictor");
                thread.setDaemon(true);
                return thread;
            }
    );

    public SessionStore(@Value("${app.session.ttl}") Duration ttl, Clock clock) {
        this.ttl = ttl;
        this.clock = clock;
        this.evictor.scheduleWithFixedDelay(this::evictExpired, 1, 1, TimeUnit.MINUTES);
    }

    @PreDestroy
    void shutdown() {
        evictor.shutdownNow();
    }

    /** 새 세션을 만들어 저장한다. */
    public Session create(String userId) {
        return create(userId, userId);
    }

    /** 인증된 사용자와 요청 기기를 함께 보존하는 대화 세션을 만든다. */
    public Session create(String userId, String deviceId) {
        Instant now = clock.instant();
        Session session = new Session("cs_" + newLocalId(), userId, deviceId, now, (int) ttl.toMinutes());
        sessions.put(session.getSessionId(), session);
        log.debug("세션 생성: sessionId={} userId={}", session.getSessionId(), userId);
        return session;
    }

    /**
     * 세션을 조회한다. 유휴 TTL을 넘긴 세션은 여기서 제거되고 빈 값을 반환한다 —
     * 조회 성공 시에는 {@code lastAccessedAt}이 갱신된다(= 조회 자체가 활동으로 카운트된다).
     */
    public Optional<Session> find(String sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null) {
            return Optional.empty();
        }
        if (isExpired(session)) {
            sessions.remove(sessionId, session);
            log.debug("세션 만료: sessionId={}", sessionId);
            return Optional.empty();
        }
        session.touch(clock.instant());
        return Optional.of(session);
    }

    /** 세션을 종료 상태로 바꾸고 맵에서 제거한다. */
    public void end(String sessionId) {
        Session session = sessions.remove(sessionId);
        if (session != null) {
            session.end();
            log.debug("세션 종료: sessionId={}", sessionId);
        }
    }

    private boolean isExpired(Session session) {
        return Duration.between(session.getLastAccessedAt(), clock.instant()).compareTo(ttl) > 0;
    }

    private void evictExpired() {
        sessions.values().removeIf(this::isExpired);
    }

    private static String newLocalId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }
}

package com.kbieum.backend.conversation.session;

import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 인메모리 세션 객체. docs/backend/03-database.md 7절 스키마.
 *
 * <p>이 클래스가 담는 것은 {@link SessionStore}의 {@code ConcurrentHashMap<sessionId, Session>}
 * 값 하나뿐이다. 인스턴스는 {@link SessionStore#create(String)}로만 만든다.
 *
 * <p>🔲 {@link #getLastAccessedAt()}은 문서 스키마에는 없는 필드다 — 유휴 TTL 판단에
 * 필요해 내부 부기용으로만 둔다. 와이어로 나가는 값이 아니다.
 */
@Getter
public class Session {

    private final String sessionId;
    private final String userId;
    private SessionStatus status;
    private final Instant startedAt;
    private final int idleTimeoutMinutes;

    private final List<TaskQueueItem> taskQueue = new ArrayList<>();
    private String inProgressQueueItemId;
    private LastSystemQuestion lastSystemQuestion;
    private ReservationDraft reservationDraft;
    private RealtimeSignals realtimeSignals;

    private Instant lastAccessedAt;

    Session(String sessionId, String userId, Instant startedAt, int idleTimeoutMinutes) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.status = SessionStatus.ACTIVE;
        this.startedAt = startedAt;
        this.idleTimeoutMinutes = idleTimeoutMinutes;
        this.realtimeSignals = RealtimeSignals.zero();
        this.lastAccessedAt = startedAt;
    }

    void touch(Instant now) {
        this.lastAccessedAt = now;
    }

    public void end() {
        this.status = SessionStatus.ENDED;
    }

    public void setInProgressQueueItemId(String queueItemId) {
        this.inProgressQueueItemId = queueItemId;
    }

    public void setLastSystemQuestion(LastSystemQuestion question) {
        this.lastSystemQuestion = question;
    }

    public void setReservationDraft(ReservationDraft draft) {
        this.reservationDraft = draft;
    }

    public void setRealtimeSignals(RealtimeSignals signals) {
        this.realtimeSignals = signals;
    }
}

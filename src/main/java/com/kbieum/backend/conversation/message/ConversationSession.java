package com.kbieum.backend.conversation.message;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * {@code CONVERSATION_SESSION} 영속 이력. docs/backend/03-database.md 6절.
 *
 * <p>★ {@code sessionId}는 {@code conversation.session.Session}(인메모리 세션, 이슈 #2)과
 * 같은 값을 공유한다 — 이 엔티티는 그 세션의 <b>영속 기록</b>일 뿐 세션 자체가 아니다.
 */
@Entity
@Table(name = "conversation_session")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConversationSession {

    @Id
    @Column(name = "session_id")
    private String sessionId;

    /** USER(레인 C) 테이블이 아직 없어 FK 없이 값만 들고 있다. */
    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "status", nullable = false, length = 8)
    private ConversationSessionStatus status;

    private ConversationSession(String sessionId, String userId, Instant startedAt) {
        this.sessionId = sessionId;
        this.userId = userId;
        this.startedAt = startedAt;
        this.status = ConversationSessionStatus.ACTIVE;
    }

    public static ConversationSession start(String sessionId, String userId, Instant startedAt) {
        return new ConversationSession(sessionId, userId, startedAt);
    }

    public void end(Instant endedAt) {
        this.status = ConversationSessionStatus.ENDED;
        this.endedAt = endedAt;
    }
}

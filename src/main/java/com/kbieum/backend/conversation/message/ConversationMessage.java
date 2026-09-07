package com.kbieum.backend.conversation.message;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

/**
 * {@code CONVERSATION_MESSAGE} 한 행 = 한 사람의 발화/응답 하나. docs/backend/03-database.md 6절.
 *
 * <p>★ 이 테이블은 <b>실제 발화·응답만</b> 담는다. PIN 입력 결과 같은 인터페이스 제출은 새
 * row로 만들지 않고 {@link #recordInterfaceOutcome(InterfaceOutcome)}로 신호를 보낸 그
 * assistant 메시지에 사후 기록한다({@code ConversationMessageService} 참고).
 */
@Entity
@Table(name = "conversation_message")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConversationMessage {

    @Id
    @Column(name = "message_id")
    private String messageId;

    /** {@code CONVERSATION_SESSION.session_id} FK. */
    @Column(name = "session_id", nullable = false)
    private String sessionId;

    /** 사용자-AI 한 쌍. help_request 응답은 새 턴이 아니라 직전 턴과 같은 값을 쓴다. */
    @Column(name = "turn_seq", nullable = false)
    private int turnSeq;

    @Column(name = "sender", nullable = false, length = 16)
    private MessageSender sender;

    /** 텍스트 전용(오디오 저장 안 함). assistant가 processing이면 null. */
    @Column(name = "content", columnDefinition = "text")
    private String content;

    /** assistant 전용. user 메시지는 null. */
    @Column(name = "status", length = 16)
    private MessageStatus status;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    /** user 전용. 진행 중 슬롯 값. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parsed_input")
    private Map<String, Object> parsedInput;

    /** user 전용. 혼란표현 등 태그. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "signals")
    private Map<String, Object> signals;

    /** assistant 전용. 기본 utterance. */
    @Column(name = "trigger", length = 16)
    private MessageTrigger trigger;

    /** assistant 전용. 이 메시지가 무엇을 요구했는지. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "next_interface")
    private NextInterface nextInterface;

    /** assistant 전용. {@link #nextInterface}가 어떻게 끝났는지 — 신호를 보낸 이 메시지에 사후 기록된다. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "interface_outcome")
    private InterfaceOutcome interfaceOutcome;

    /** TASK_INSTANCE(레인 B) 미생성 — FK 없이 값만 들고 있다. */
    @Column(name = "task_instance_id")
    private String taskInstanceId;

    /** TASK_STEP(레인 B) 미생성 — FK 없이 값만 들고 있다. */
    @Column(name = "step_id")
    private String stepId;

    private ConversationMessage(String messageId, String sessionId, int turnSeq, MessageSender sender,
                                 String content, MessageStatus status, MessageTrigger trigger,
                                 NextInterface nextInterface, Map<String, Object> parsedInput,
                                 Map<String, Object> signals, Instant requestedAt, Instant completedAt) {
        this.messageId = messageId;
        this.sessionId = sessionId;
        this.turnSeq = turnSeq;
        this.sender = sender;
        this.content = content;
        this.status = status;
        this.trigger = trigger;
        this.nextInterface = nextInterface;
        this.parsedInput = parsedInput;
        this.signals = signals;
        this.requestedAt = requestedAt;
        this.completedAt = completedAt;
    }

    public static ConversationMessage userUtterance(String messageId, String sessionId, int turnSeq,
                                                      String content, Map<String, Object> parsedInput,
                                                      Map<String, Object> signals, Instant requestedAt) {
        return new ConversationMessage(messageId, sessionId, turnSeq, MessageSender.USER,
                content, null, null, null, parsedInput, signals, requestedAt, requestedAt);
    }

    public static ConversationMessage assistantUtterance(String messageId, String sessionId, int turnSeq,
                                                           String content, MessageStatus status,
                                                           NextInterface nextInterface,
                                                           Instant requestedAt, Instant completedAt) {
        return new ConversationMessage(messageId, sessionId, turnSeq, MessageSender.ASSISTANT,
                content, status, MessageTrigger.UTTERANCE, nextInterface, null, null, requestedAt, completedAt);
    }

    /**
     * ★ user row를 만들지 않는다 — {@code turnSeq}는 새 턴이 아니라 <b>직전 턴과 같은 값</b>을
     * 그대로 받는다(docs/backend/03-database.md 6-1절).
     */
    public static ConversationMessage helpRequest(String messageId, String sessionId, int turnSeq,
                                                    String content, Instant requestedAt) {
        return new ConversationMessage(messageId, sessionId, turnSeq, MessageSender.ASSISTANT,
                content, MessageStatus.READY, MessageTrigger.HELP_REQUEST, null, null, null,
                requestedAt, requestedAt);
    }

    /** 신호를 보낸 이 메시지에 결과를 사후 기록한다 — 새 메시지 row를 만들지 않는다. */
    public void recordInterfaceOutcome(InterfaceOutcome outcome) {
        this.interfaceOutcome = outcome;
    }
}

package com.kbieum.backend.conversation.message;

/**
 * {@code CONVERSATION_MESSAGE.status} — assistant 메시지 전용. docs/backend/03-database.md 6절.
 * DB엔 소문자로 남는다. user 메시지는 이 컬럼이 {@code null}이다.
 */
public enum MessageStatus {
    PROCESSING,
    READY,
    FAILED
}

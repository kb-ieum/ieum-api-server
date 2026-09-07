package com.kbieum.backend.conversation.message;

/**
 * {@code CONVERSATION_MESSAGE.trigger} — assistant 메시지 전용. docs/backend/03-database.md 6절.
 * DB엔 소문자(언더스코어 포함)로 남는다. 기본값은 {@link #UTTERANCE}.
 *
 * <p>★ {@link #HELP_REQUEST}는 user row 없이 assistant row만 만들고, 그 row의
 * {@code turn_seq}는 새 턴이 아니라 <b>직전 턴과 같은 값</b>을 쓴다 — 사용자가 하지 않은
 * 말을 이력에 적지 않기 위해서다.
 */
public enum MessageTrigger {
    UTTERANCE,
    HELP_REQUEST
}

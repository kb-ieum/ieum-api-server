package com.kbieum.backend.conversation.session;

/** {@code Session.last_system_question.expected_answer_shape} — docs/backend/03-database.md 7절. */
public enum ExpectedAnswerShape {
    YES_NO,
    SLOT_VALUE,
    FREE_TEXT
}

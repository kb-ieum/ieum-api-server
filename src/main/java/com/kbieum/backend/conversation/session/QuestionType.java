package com.kbieum.backend.conversation.session;

/** {@code Session.last_system_question.question_type} — docs/backend/03-database.md 7절. */
public enum QuestionType {
    CONFIRM,
    SLOT_REQUEST,
    VAGUE_CLARIFY,
    /** "이어서 OO도 도와드릴까요?" — 큐에 대기중인 업무를 지금 이어갈지 묻는 질문. */
    QUEUE_NEXT_CONFIRM
}

package com.kbieum.backend.conversation.session;

/**
 * {@code Session.last_system_question} — 서버가 마지막으로 던진 질문. docs/backend/03-database.md 7절.
 * 다음 발화가 이 질문에 대한 답인지 판단하는 기준이 된다.
 */
public record LastSystemQuestion(
        String targetInstanceId,
        QuestionType questionType,
        ExpectedAnswerShape expectedAnswerShape,
        String questionTextOrIntentSummary
) {
}

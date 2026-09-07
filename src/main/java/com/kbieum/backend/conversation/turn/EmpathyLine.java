package com.kbieum.backend.conversation.turn;

/**
 * LLM이 만든 {@code empathy_line} 검증 — docs/backend/04-conversation-pipeline.md 3-7절
 * 제약("1문장, 40자 이내")을 코드 레벨에서 한 번 더 막는다.
 *
 * <p>프롬프트(nlu/llm)에 이미 같은 제약을 넣어뒀지만, 응답 조립은 실행 결과에 붙는
 * 문장이 나가는 지점이라 여기서는 LLM 출력을 그대로 믿지 않는다.
 */
public final class EmpathyLine {

    private static final int MAX_LENGTH = 40;

    private EmpathyLine() {
    }

    /**
     * @return 제약을 지키면 앞뒤 공백만 제거해서 그대로, 어기면(비어 있거나 40자를
     *         넘거나 문장이 두 개 이상이면) {@code null} — 3-7절 "부적절하면 null"과
     *         같은 취급이다.
     */
    public static String sanitize(String rawLine) {
        if (rawLine == null) {
            return null;
        }
        String trimmed = rawLine.strip();
        if (trimmed.isEmpty() || trimmed.length() > MAX_LENGTH || !isSingleSentence(trimmed)) {
            return null;
        }
        return trimmed;
    }

    /** 문장 종결부호(.!?)가 문자열 맨 끝이 아닌 곳에 있으면 문장이 두 개 이상이라고 본다. */
    private static boolean isSingleSentence(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.' || c == '!' || c == '?') {
                return i == text.length() - 1;
            }
        }
        return true; // 종결부호가 아예 없는 것도 이 서비스 말투에선 정상(예: "...힘드시겠어요")
    }
}

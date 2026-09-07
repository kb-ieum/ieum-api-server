package com.kbieum.backend.conversation.turn;

/**
 * [LLM {@code empathy_line}] + [템플릿 업무 문장] 조립 —
 * docs/backend/04-conversation-pipeline.md 5절 "혼합 발화 조립 순서".
 *
 * <p>★ 두 부분을 한 번에 생성하지 않고 <b>이어 붙인다</b> — 업무 문장의 정확성을
 * 보장하면서 반응은 자연스럽게 만들기 위해서다. 순서는 항상 공감이 먼저다.
 */
public final class ResponseAssembler {

    private ResponseAssembler() {
    }

    /**
     * @param empathyLine      LLM이 만든 공감 한마디. {@code null}이거나
     *                         {@link EmpathyLine} 제약을 어기면 붙이지 않는다.
     * @param templateSentence 고정 템플릿 문장(값 치환이 끝난 상태). 항상 붙는다 —
     *                         {@link com.kbieum.backend.contract.envelope.Envelope#message()}는
     *                         항상 non-null·non-empty여야 하므로 이 인자도 그래야 한다.
     */
    public static String assemble(String empathyLine, String templateSentence) {
        String safeEmpathy = EmpathyLine.sanitize(empathyLine);
        if (safeEmpathy == null) {
            return templateSentence;
        }
        return safeEmpathy + " " + templateSentence;
    }
}

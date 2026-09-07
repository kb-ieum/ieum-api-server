package com.kbieum.backend.conversation.turn;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** docs/backend/04-conversation-pipeline.md 3-7절 "1문장, 40자 이내" 검증. */
class EmpathyLineTest {

    @Test
    void 짧고_종결부호_없는_한_문장은_그대로_통과한다() {
        assertThat(EmpathyLine.sanitize("무릎 아프시면 많이 불편하시겠어요")).isEqualTo("무릎 아프시면 많이 불편하시겠어요");
    }

    @Test
    void 마침표로_끝나는_한_문장도_통과한다() {
        assertThat(EmpathyLine.sanitize("무릎 아프시면 많이 불편하시겠어요.")).isEqualTo("무릎 아프시면 많이 불편하시겠어요.");
    }

    @Test
    void 앞뒤_공백은_제거된다() {
        assertThat(EmpathyLine.sanitize("  힘드셨겠어요  ")).isEqualTo("힘드셨겠어요");
    }

    @Test
    void 길이_40자_넘으면_null이다() {
        String tooLong = "가".repeat(41);
        assertThat(EmpathyLine.sanitize(tooLong)).isNull();
    }

    @Test
    void 길이_40자는_통과한다() {
        String exactly40 = "가".repeat(40);
        assertThat(EmpathyLine.sanitize(exactly40)).isEqualTo(exactly40);
    }

    @Test
    void 문장이_두_개_이상이면_null이다() {
        assertThat(EmpathyLine.sanitize("힘드셨겠어요. 그래도 잘하고 계세요.")).isNull();
    }

    @Test
    void null과_빈_문자열은_null이다() {
        assertThat(EmpathyLine.sanitize(null)).isNull();
        assertThat(EmpathyLine.sanitize("")).isNull();
        assertThat(EmpathyLine.sanitize("   ")).isNull();
    }
}

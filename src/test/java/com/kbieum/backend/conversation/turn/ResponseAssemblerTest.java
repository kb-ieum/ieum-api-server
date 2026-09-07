package com.kbieum.backend.conversation.turn;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 완료 조건: "[LLM empathy_line] + [템플릿 문장] 순서로 이어붙이는지 확인 (한 번에
 * 생성하지 않음)".
 */
class ResponseAssemblerTest {

    @Test
    void 유효한_공감_한마디는_템플릿_앞에_붙는다() {
        String result = ResponseAssembler.assemble("많이 힘드셨겠어요", ResponseTemplates.TRANSFER_VAGUE_ENTRY);

        assertThat(result).isEqualTo("많이 힘드셨겠어요 " + ResponseTemplates.TRANSFER_VAGUE_ENTRY);
    }

    @Test
    void 공감이_null이면_템플릿만_나간다() {
        assertThat(ResponseAssembler.assemble(null, ResponseTemplates.ASK_RECIPIENT))
                .isEqualTo(ResponseTemplates.ASK_RECIPIENT);
    }

    @Test
    void 공감이_3_7절_제약을_어기면_붙이지_않고_템플릿만_나간다() {
        String tooLong = "가".repeat(41);

        assertThat(ResponseAssembler.assemble(tooLong, ResponseTemplates.ASK_AMOUNT))
                .isEqualTo(ResponseTemplates.ASK_AMOUNT);
    }
}

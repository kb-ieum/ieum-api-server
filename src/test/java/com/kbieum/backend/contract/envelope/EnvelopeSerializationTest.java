package com.kbieum.backend.contract.envelope;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.value.ActionProgressId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 와이어 계약 검증 — ieum-spec/shared/03-api-contract.md 4절·05-next-data-schemas.md는
 * {@code next.kind}가 소문자 문자열("action"/"state")이고 {@code context.action_progress_id}가
 * 평문 문자열이라고 못박는다. {@link TurnPollResponse}의 기존 주석도 이 위험을 이미 지적하고
 * 있었다 — 이 테스트는 그 경고가 실제로 맞는지(그리고 고친 뒤엔 안 맞는지) 확인한다.
 *
 * <p>FE({@code ieum-client}) 쪽 {@code NextPayload.fromJson}·{@code ConversationEnvelope.fromJson}이
 * 정확히 이 형태(소문자 kind, 평문 context.action_progress_id)를 기대하고 파싱한다 — 어긋나면
 * next/context를 쓰는 모든 흐름이 조용히 깨진다({@code NextHandler}가 "알 수 없는 next.kind"로
 * 폴백하고, action_progress_id를 못 읽어 진행중 업무 화면 복원이 안 된다).
 */
class EnvelopeSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void next_kind은_소문자_문자열로_나간다() throws Exception {
        NextDirective next = NextDirective.ofAction(ActionId.FIN_04_TRANSFER, Map.of());

        String json = objectMapper.writeValueAsString(next);
        var tree = objectMapper.readTree(json);

        assertThat(tree.get("kind").asText()).isEqualTo("action");
        assertThat(tree.get("id").asText()).isEqualTo("FIN_04_TRANSFER");
    }

    @Test
    void context는_action_progress_id_키에_평문_문자열을_담는다() throws Exception {
        TurnContext context = new TurnContext(new ActionProgressId("ap_abc123"));

        String json = objectMapper.writeValueAsString(context);
        var tree = objectMapper.readTree(json);

        assertThat(tree.get("action_progress_id").asText()).isEqualTo("ap_abc123");
    }

    @Test
    void envelope_전체를_직렬화하면_next_context가_계약대로_평문으로_나간다() throws Exception {
        Envelope envelope = new Envelope("송금했어요", null,
                NextDirective.ofState(com.kbieum.backend.contract.value.StateId.CHANNEL_SWITCH_SUGGESTED,
                        Map.of("task_summary", "송금")),
                new TurnContext(new ActionProgressId("ap_xyz789")));

        var tree = objectMapper.readTree(objectMapper.writeValueAsString(envelope));

        assertThat(tree.get("next").get("kind").asText()).isEqualTo("state");
        assertThat(tree.get("context").get("action_progress_id").asText()).isEqualTo("ap_xyz789");
    }
}

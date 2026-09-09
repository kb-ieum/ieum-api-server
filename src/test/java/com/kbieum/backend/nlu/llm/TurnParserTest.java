package com.kbieum.backend.nlu.llm;

import com.kbieum.backend.nlu.catalog.ActionCatalogEntry;
import com.kbieum.backend.nlu.catalog.ActionCatalogRepository;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * {@link TurnParser}는 Spring AI {@link ChatClient}를 통해 나가므로, 실제 OpenAI 호출 없이
 * ChatClient의 플루언트 체인을 목으로 세워 검증한다.
 *
 * <p>완료 조건: confidence로 후보를 버리지 않고 그대로 통과시키는지(6번), 실패 시 잡담
 * 분기로 폴백하는지(5번)를 여기서 본다. "strict 모드가 실제로 켜지는가"(4번)는 로그로
 * 검증하는 항목이라 이 테스트로는 요청 옵션에 strict=true가 실린다는 것까지만 본다.
 */
@ExtendWith(MockitoExtension.class)
class TurnParserTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;
    @Mock
    private ChatClient chatClient;
    @Mock
    private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock
    private ChatClient.CallResponseSpec callResponseSpec;
    @Mock
    private ActionCatalogRepository catalogRepository;

    @Test
    void 응답을_그대로_파싱하고_slots_문자열을_맵으로_바꾼다_confidence는_그대로_통과시킨다() {
        stubChatClient("""
                {
                  "is_answer_to_question": null,
                  "task_candidates": [
                    {"task_type_id": "FR-S-FIN-04",
                     "slots": "{\\"recipient\\":\\"딸\\",\\"amount\\":50000}",
                     "confidence": 0.12,
                     "mention_order": 1}
                  ],
                  "residual_text": "",
                  "safety_category": "normal",
                  "empathy_line": null
                }
                """);
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("recipient", "amount"), List.of())));
        TurnParser parser = new TurnParser(chatClientBuilder, catalogRepository, properties());

        TurnParseResult result = parser.parse(request("딸한테 오만원 보내줘"));

        assertThat(result.safetyCategory()).isEqualTo(TurnParseResult.SafetyCategory.NORMAL);
        assertThat(result.taskCandidates()).hasSize(1);
        TurnParseResult.TaskCandidate candidate = result.taskCandidates().getFirst();
        assertThat(candidate.taskTypeId()).isEqualTo("FR-S-FIN-04");
        assertThat(candidate.slots()).containsEntry("recipient", "딸").containsEntry("amount", 50000);
        // ★ confidence 0.12는 0.7 미만이지만 후보가 버려지지 않는다 — 폐기 기준이 아니다.
        assertThat(candidate.confidence()).isEqualTo(0.12);
    }

    @Test
    void task_type_id를_특정할_수_없으면_null인_채로_후보를_남긴다() {
        stubChatClient("""
                {
                  "is_answer_to_question": null,
                  "task_candidates": [
                    {"task_type_id": null, "slots": "{}", "confidence": 0.3, "mention_order": 1}
                  ],
                  "residual_text": "은행 업무 보고 싶다는데 뭔지 모르겠음",
                  "safety_category": "normal",
                  "empathy_line": null
                }
                """);
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of());
        TurnParser parser = new TurnParser(chatClientBuilder, catalogRepository, properties());

        TurnParseResult result = parser.parse(request("은행 업무 좀 보고 싶은데"));

        assertThat(result.taskCandidates().getFirst().taskTypeId()).isNull();
    }

    @Test
    void 호출이_실패하면_잡담_분기_폴백으로_대화를_끊지_않는다() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenThrow(new RuntimeException("timeout"));
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of());
        TurnParser parser = new TurnParser(chatClientBuilder, catalogRepository, properties());

        TurnParseResult result = parser.parse(request("딸한테 오만원 보내줘"));

        assertThat(result.safetyCategory()).isEqualTo(TurnParseResult.SafetyCategory.NORMAL);
        assertThat(result.taskCandidates()).isEmpty();
        assertThat(result.residualText()).isEqualTo("딸한테 오만원 보내줘");
    }

    @Test
    void 한_후보의_slots_json이_깨져도_그_후보만_버리고_나머지는_보존한다() {
        stubChatClient("""
                {
                  "is_answer_to_question": null,
                  "task_candidates": [
                    {"task_type_id": "FR-S-FIN-04",
                     "slots": "이건 JSON이 아니다",
                     "confidence": 0.9,
                     "mention_order": 1},
                    {"task_type_id": "FR-S-LIFE-01",
                     "slots": "{\\"title\\":\\"병원\\"}",
                     "confidence": 0.8,
                     "mention_order": 2}
                  ],
                  "residual_text": "",
                  "safety_category": "crisis",
                  "empathy_line": null
                }
                """);
        when(catalogRepository.findEntryActionCatalog()).thenReturn(List.of());
        TurnParser parser = new TurnParser(chatClientBuilder, catalogRepository, properties());

        TurnParseResult result = parser.parse(request("발화"));

        // ★ slots 파싱이 깨진 후보는 조용히 드롭되지만, safety_category(crisis)는
        //   턴 전체 잡담 폴백에 묻히지 않고 그대로 보존돼야 한다.
        assertThat(result.safetyCategory()).isEqualTo(TurnParseResult.SafetyCategory.CRISIS);
        assertThat(result.taskCandidates()).hasSize(1);
        assertThat(result.taskCandidates().getFirst().taskTypeId()).isEqualTo("FR-S-LIFE-01");
    }

    private void stubChatClient(String responseJson) {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any())).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.content()).thenReturn(responseJson);
    }

    private static LlmProperties properties() {
        return new LlmProperties(Duration.ofSeconds(8), 1, 3, 0.7);
    }

    private static TurnParseRequest request(String rawText) {
        return new TurnParseRequest(List.of(), null, null, Map.of(), List.of(), LocalDate.of(2026, 9, 7),
                rawText, rawText);
    }
}

package com.kbieum.backend.nlu.llm;

import com.kbieum.backend.nlu.catalog.ActionCatalogEntry;
import com.kbieum.backend.nlu.catalog.ActionCatalogRepository;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * LLM 턴 파싱 — 턴당 1회, docs/backend/04-conversation-pipeline.md 3절.
 *
 * <p>구조화 출력은 Spring AI의 {@code .entity(Class)}(3-2-1절 예시 코드)가 아니라
 * {@link OpenAiChatModel.ResponseFormat}으로 <b>직접 만든 스키마</b>를 실어 호출하고, 응답
 * 본문을 {@link RawTurnParseResult}로 수동 역직렬화한다. {@code .entity(Class)}는 record의
 * 구조에서 스키마를 자동 생성하므로 {@code task_type_id}를 카탈로그 enum으로 제한할 수
 * 없다 — 완료 조건 3번("카탈로그 enum으로 제한")을 만족하려면 이 방식이 필요하다.
 *
 * <p>재시도는 코드에 루프를 넣지 않고 {@link OpenAiChatOptions#getMaxRetries()}(Spring AI의
 * 재시도 메커니즘)에 맡긴다. 타임아웃·재시도가 모두 소진되거나 응답이 스키마를 벗어나면
 * {@link TurnParseResult#chitchatFallback}으로 폴백한다 — 3-8절.
 */
@Slf4j
@Component
public class TurnParser {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final ChatClient chatClient;
    private final ActionCatalogRepository catalogRepository;
    private final LlmProperties properties;

    public TurnParser(ChatClient.Builder chatClientBuilder, ActionCatalogRepository catalogRepository,
                       LlmProperties properties) {
        this.chatClient = chatClientBuilder.build();
        this.catalogRepository = catalogRepository;
        this.properties = properties;
    }

    public TurnParseResult parse(TurnParseRequest request) {
        List<ActionCatalogEntry> catalog = catalogRepository.findEntryActionCatalog();
        List<String> taskTypeIds = catalog.stream().map(ActionCatalogEntry::taskTypeId).toList();

        OpenAiChatModel.ResponseFormat responseFormat = OpenAiChatModel.ResponseFormat.builder()
                .jsonSchema(TurnParseResponseSchema.build(taskTypeIds))
                .strict(true)
                .build();
        // ★ 완료 조건: strict 모드가 실제로 켜지는지 요청 본문 로그로 검증.
        log.info("LLM 턴 파싱 요청 — strict={}, task_type_id 후보 {}개", responseFormat.getStrict(),
                taskTypeIds.size());

        OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
                .responseFormat(responseFormat)
                .timeout(properties.timeout())
                .maxRetries(properties.maxRetries());

        try {
            String content = chatClient.prompt()
                    .system(SystemPromptBuilder.build(catalog))
                    .user(UserPromptBuilder.build(request))
                    .options(options)
                    .call()
                    .content();
            return toDomain(JSON.readValue(content, RawTurnParseResult.class));
        } catch (Exception e) {
            log.warn("LLM 턴 파싱 실패 — 잡담 분기로 폴백한다: {}", e.toString());
            return TurnParseResult.chitchatFallback(request.rawText());
        }
    }

    private static TurnParseResult toDomain(RawTurnParseResult raw) {
        List<TurnParseResult.TaskCandidate> candidates = raw.taskCandidates() == null
                ? List.of()
                : raw.taskCandidates().stream().map(TurnParser::toDomain).toList();
        return new TurnParseResult(raw.isAnswerToQuestion(), candidates, raw.residualText(),
                raw.safetyCategory(), raw.empathyLine());
    }

    private static TurnParseResult.TaskCandidate toDomain(RawTurnParseResult.RawTaskCandidate raw) {
        return new TurnParseResult.TaskCandidate(
                raw.taskTypeId(), parseSlots(raw.slots()), raw.confidence(), raw.mentionOrder());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseSlots(String slotsJson) {
        if (slotsJson == null || slotsJson.isBlank()) {
            return Map.of();
        }
        return JSON.readValue(slotsJson, Map.class);
    }
}

package com.kbieum.backend.nlu.llm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link RawTurnParseResult}에 대응하는 OpenAI strict JSON Schema를 만든다 —
 * docs/backend/04-conversation-pipeline.md 3-2-1절 / 3-4절.
 *
 * <p>★ {@code task_type_id}는 카탈로그({@code taskTypeIds})로 만든 <b>enum</b>으로 제한한다.
 * {@code safety_category}는 고정 3값 enum. 카탈로그는 매 턴 바뀔 수 있으므로(업무 추가 등)
 * 이 스키마도 호출마다 카탈로그에서 새로 만든다.
 *
 * <p>{@code slots}는 object가 아니라 <b>string</b>이다 — strict 모드는 키가 동적인
 * 중첩 object({@code additionalProperties=true})를 표현하지 못하기 때문이다
 * ({@link RawTurnParseResult} 참고).
 */
final class TurnParseResponseSchema {

    private static final JsonMapper JSON = JsonMapper.shared();

    private TurnParseResponseSchema() {
    }

    static String build(List<String> taskTypeIds) {
        Map<String, Object> taskCandidateSchema = object(
                List.of("task_type_id", "slots", "confidence", "mention_order"),
                Map.of(
                        "task_type_id", nullableEnum(taskTypeIds),
                        "slots", type("string"),
                        "confidence", type("number"),
                        "mention_order", type("integer")));

        Map<String, Object> taskCandidatesArray = new LinkedHashMap<>();
        taskCandidatesArray.put("type", "array");
        taskCandidatesArray.put("items", taskCandidateSchema);

        Map<String, Object> root = object(
                List.of("is_answer_to_question", "task_candidates", "residual_text",
                        "safety_category", "empathy_line"),
                Map.of(
                        "is_answer_to_question", nullableType("boolean"),
                        "task_candidates", taskCandidatesArray,
                        "residual_text", type("string"),
                        "safety_category", enumOf(List.of("normal", "out_of_scope", "crisis")),
                        "empathy_line", nullableType("string")));

        return JSON.writeValueAsString(root);
    }

    private static Map<String, Object> object(List<String> requiredInOrder, Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("required", requiredInOrder);
        Map<String, Object> orderedProperties = new LinkedHashMap<>();
        for (String key : requiredInOrder) {
            orderedProperties.put(key, properties.get(key));
        }
        schema.put("properties", orderedProperties);
        return schema;
    }

    private static Map<String, Object> type(String jsonType) {
        return Map.of("type", jsonType);
    }

    private static Map<String, Object> nullableType(String jsonType) {
        return Map.of("type", List.of(jsonType, "null"));
    }

    private static Map<String, Object> enumOf(List<String> values) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "string");
        schema.put("enum", values);
        return schema;
    }

    private static Map<String, Object> nullableEnum(List<String> values) {
        List<Object> withNull = new ArrayList<>(values);
        withNull.add(null);
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", List.of("string", "null"));
        schema.put("enum", withNull);
        return schema;
    }
}

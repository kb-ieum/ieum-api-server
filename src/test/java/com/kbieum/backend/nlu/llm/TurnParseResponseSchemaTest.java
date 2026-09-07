package com.kbieum.backend.nlu.llm;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 완료 조건: "task_type_id가 카탈로그 enum으로 제한됨, safety_category가 3값 enum으로
 * 제한됨" — 실제로 만들어진 JSON Schema를 파싱해서 확인한다.
 */
class TurnParseResponseSchemaTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    @Test
    void task_type_id는_카탈로그_enum_플러스_null이다() {
        JsonNode schema = JSON.readTree(TurnParseResponseSchema.build(List.of("FR-S-FIN-04", "FR-S-LIFE-01")));

        JsonNode taskTypeIdEnum = schema.path("properties").path("task_candidates")
                .path("items").path("properties").path("task_type_id").path("enum");

        assertThat(toTextList(taskTypeIdEnum)).containsExactlyInAnyOrder("FR-S-FIN-04", "FR-S-LIFE-01", null);
    }

    @Test
    void safety_category는_고정_3값_enum이다() {
        JsonNode schema = JSON.readTree(TurnParseResponseSchema.build(List.of()));

        JsonNode safetyCategoryEnum = schema.path("properties").path("safety_category").path("enum");

        assertThat(toTextList(safetyCategoryEnum)).containsExactly("normal", "out_of_scope", "crisis");
    }

    @Test
    void 모든_object가_strict_모드_요건대로_additionalProperties_false와_전체_required를_가진다() {
        JsonNode schema = JSON.readTree(TurnParseResponseSchema.build(List.of("FR-S-FIN-04")));

        assertObjectIsStrict(schema);
        assertObjectIsStrict(schema.path("properties").path("task_candidates").path("items"));
    }

    private static void assertObjectIsStrict(JsonNode objectSchema) {
        assertThat(objectSchema.path("additionalProperties").asBoolean()).isFalse();
        List<String> propertyNames = new java.util.ArrayList<>(objectSchema.get("properties").propertyNames());
        List<String> required = toTextList(objectSchema.path("required"));
        assertThat(required).containsExactlyInAnyOrderElementsOf(propertyNames);
    }

    private static List<String> toTextList(JsonNode arrayNode) {
        List<String> values = new java.util.ArrayList<>();
        arrayNode.forEach(node -> values.add(node.isNull() ? null : node.asString()));
        return values;
    }
}

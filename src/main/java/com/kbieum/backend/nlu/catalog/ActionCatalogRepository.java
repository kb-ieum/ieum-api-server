package com.kbieum.backend.nlu.catalog;

import com.kbieum.backend.contract.action.ActionId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * LLM action 카탈로그 조회 — docs/backend/04-conversation-pipeline.md 3-2절의 조인 쿼리
 * 그대로다. ★ 카탈로그는 여기서 <b>생성</b>한다 — 사람이 프롬프트에 손으로 적지 않는다.
 *
 * <p>{@code step_order = 1}인 단계의 action만 담는다(업무당 1행, 다단계 업무도 한 번만).
 * {@code feasible='N'}인 진입 action(FIN-08~10)도 <b>포함</b>한다 — LLM이 "상품 상담 받고
 * 싶어"를 분류는 해야 하기 때문이다(실제 차단은 서버의 전제조건 검사가 한다).
 *
 * <p>R1: {@code nlu}는 {@code contract}에만 의존해야 하지만, 이 조회는 {@code channel}(레인 B)
 * 소유 테이블({@code task_step}/{@code task_type})을 읽는다. 조회 포트를 추가하는 비용보다
 * "카탈로그 생성은 A 소유"라는 문서 규칙(01-architecture.md 7절)이 우선한다고 판단해 A가
 * 직접 읽기 전용 SQL로 조회한다 — B는 이 테이블에 쓰기만, A는 읽기만 하므로 데이터 소유권
 * 자체는 바뀌지 않는다. 팀 동석 시 확인이 필요하면 {@code contract.port}에 조회 포트를
 * 추가하는 것으로 바꿀 수 있다.
 */
@Repository
@RequiredArgsConstructor
public class ActionCatalogRepository {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final JdbcTemplate jdbcTemplate;

    public List<ActionCatalogEntry> findEntryActionCatalog() {
        return jdbcTemplate.query("""
                SELECT t.task_type_id, a.action_id, t.domain, a.label, a.field_schema::text AS field_schema
                FROM   action_master a
                JOIN   task_step     s ON s.action_id = a.action_id
                JOIN   task_type     t ON t.task_type_id = s.task_type_id
                WHERE  a.family = 'TASK_STEP' AND s.step_order = 1
                ORDER  BY t.domain, a.action_id
                """, (rs, rowNum) -> {
            List<Map<String, Object>> fields = parseFieldSchema(rs.getString("field_schema"));
            List<String> required = new ArrayList<>();
            List<String> optional = new ArrayList<>();
            for (Map<String, Object> field : fields) {
                String key = (String) field.get("key");
                boolean isRequired = Boolean.TRUE.equals(field.get("required"));
                (isRequired ? required : optional).add(key);
            }
            return new ActionCatalogEntry(
                    rs.getString("task_type_id"), rs.getString("action_id"), rs.getString("domain"), rs.getString("label"),
                    List.copyOf(required), List.copyOf(optional));
        });
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> parseFieldSchema(String fieldSchemaJson) {
        if (fieldSchemaJson == null) {
            return List.of();
        }
        return JSON.readValue(fieldSchemaJson, List.class);
    }

    /**
     * action 하나의 {@code label}·{@code field_schema}(label·type 포함)를 읽는다.
     * {@link #findEntryActionCatalog()}와 달리 진입 action(step_order=1)뿐 아니라 게이트를
     * 포함한 모든 action에 쓴다 — {@code GET/PATCH /actions/{id}...}(이슈 #30)가 화면에
     * 그릴 필드 목록을 만드는 데 쓴다.
     */
    public Optional<ActionMasterView> findActionMaster(ActionId actionId) {
        ActionMasterRow row = jdbcTemplate.query(
                "SELECT label, field_schema::text AS field_schema FROM action_master WHERE action_id = ?",
                rs -> rs.next() ? new ActionMasterRow(rs.getString("label"), rs.getString("field_schema")) : null,
                actionId.value());
        if (row == null) {
            return Optional.empty();
        }
        List<ActionFieldSpec> fields = parseFieldSchema(row.fieldSchemaJson()).stream()
                .map(field -> new ActionFieldSpec(
                        (String) field.get("key"),
                        (String) field.getOrDefault("label", field.get("key")), // ★ label 미정이면 key로 대체
                        (String) field.get("type"),
                        Boolean.TRUE.equals(field.get("required"))))
                .toList();
        return Optional.of(new ActionMasterView(row.label(), fields));
    }

    private record ActionMasterRow(String label, String fieldSchemaJson) {
    }
}

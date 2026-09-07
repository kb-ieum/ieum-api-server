package com.kbieum.backend.nlu.catalog;

import java.util.List;

/**
 * LLM 프롬프트 카탈로그의 행 하나 — {@code ACTION_MASTER ⋈ TASK_STEP ⋈ TASK_TYPE}
 * ({@code step_order = 1})의 결과. docs/backend/04-conversation-pipeline.md 3-2절.
 *
 * @param taskTypeId        {@code TASK_TYPE.task_type_id} — LLM 출력 스키마의 {@code task_candidates
 *                          [].task_type_id} enum 값 그 자체 (예: {@code FR-S-FIN-04})
 * @param actionId          {@code ACTION_MASTER.action_id} — 진입 action (업무당 1개)
 * @param domain            {@code TASK_TYPE.domain} — {@code FIN} | {@code LIFE}
 * @param label             {@code ACTION_MASTER.label} — 사용자 표시용 문구
 * @param requiredFieldKeys {@code field_schema}에서 {@code required=true}인 필드 key들 (순서 보존)
 * @param optionalFieldKeys {@code field_schema}에서 {@code required=false}인 필드 key들 (순서 보존)
 */
public record ActionCatalogEntry(
        String taskTypeId,
        String actionId,
        String domain,
        String label,
        List<String> requiredFieldKeys,
        List<String> optionalFieldKeys
) {
}

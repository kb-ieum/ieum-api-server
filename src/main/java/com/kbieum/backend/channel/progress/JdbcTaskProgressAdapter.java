package com.kbieum.backend.channel.progress;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** CHN-03 업무, 단계, action 진행 상태의 PostgreSQL 구현. */
@Component
@RequiredArgsConstructor
public class JdbcTaskProgressAdapter implements TaskProgressPort {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public String createInstance(String userId, String sessionId, ActionId actionId) {
        TaskStart start = jdbcTemplate.query("""
                SELECT ts.task_type_id
                FROM task_step ts
                WHERE ts.action_id = ?
                """, rs -> rs.next() ? new TaskStart(rs.getString("task_type_id")) : null,
                actionId.value());
        if (start == null) {
            throw notFound("업무 단계 action을 찾을 수 없습니다: " + actionId.value());
        }

        List<StepRow> steps = jdbcTemplate.query("""
                SELECT step_id
                FROM task_step
                WHERE task_type_id = ?
                ORDER BY step_order
                """, (rs, rowNum) -> new StepRow(rs.getString("step_id")), start.taskTypeId());
        if (steps.isEmpty()) {
            throw notFound("업무 단계를 찾을 수 없습니다: " + start.taskTypeId());
        }

        String instanceId = newId("ti_");
        jdbcTemplate.update("""
                INSERT INTO task_instance
                    (instance_id, user_id, task_type_id, session_id, status, created_at, current_step_id)
                VALUES (?, ?, ?, ?, 'in_progress', CURRENT_TIMESTAMP, ?)
                """, instanceId, userId, start.taskTypeId(), sessionId, steps.getFirst().stepId());

        for (StepRow step : steps) {
            String progressId = newId("pg_");
            jdbcTemplate.update("""
                    INSERT INTO task_step_progress (progress_id, instance_id, step_id, status)
                    VALUES (?, ?, ?, 'pending')
                    """, progressId, instanceId, step.stepId());
            createActionProgress(progressId, step.stepId());
        }
        return instanceId;
    }

    @Override
    @Transactional(readOnly = true)
    public StepView currentStep(String taskInstanceId) {
        CurrentStep step = jdbcTemplate.query("""
                SELECT ts.step_id, tsp.progress_id, ts.step_order, ts.action_id,
                       ts.expected_duration_min, ts.task_type_id,
                       ts.physical_delivery_method, ts.document_signature_requirement,
                       am.feasible
                FROM task_instance ti
                JOIN task_step ts ON ts.step_id = ti.current_step_id
                JOIN task_step_progress tsp
                  ON tsp.instance_id = ti.instance_id AND tsp.step_id = ts.step_id
                JOIN action_master am ON am.action_id = ts.action_id
                WHERE ti.instance_id = ? AND ti.status = 'in_progress'
                """, rs -> rs.next() ? new CurrentStep(
                        rs.getString("step_id"), rs.getString("progress_id"), rs.getInt("step_order"),
                        rs.getString("action_id"), rs.getInt("expected_duration_min"),
                        rs.getString("task_type_id"), rs.getString("physical_delivery_method"),
                        rs.getString("document_signature_requirement"), rs.getString("feasible")) : null,
                taskInstanceId);
        if (step == null) {
            throw notFound("현재 진행 중인 단계를 찾을 수 없습니다: " + taskInstanceId);
        }

        List<ActionId> gates = jdbcTemplate.query("""
                SELECT action_id
                FROM task_step_gate
                WHERE step_id = ?
                ORDER BY action_id
                """, (rs, rowNum) -> ActionId.valueOf(rs.getString("action_id")), step.stepId());
        boolean unsupportedGate = Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM task_step_gate tsg
                    JOIN action_master am ON am.action_id = tsg.action_id
                    WHERE tsg.step_id = ? AND am.feasible = 'N'
                )
                """, Boolean.class, step.stepId()));
        boolean inPerson = isConsultation(step.taskTypeId())
                || "실물서명필수".equals(step.signature())
                || "본인직접수령필수".equals(step.delivery())
                || "N".equals(step.feasible())
                || unsupportedGate;

        return new StepView(step.stepId(), new ProgressId(step.progressId()), step.stepOrder(),
                ActionId.valueOf(step.actionId()), gates, inPerson, step.expectedDurationMin());
    }

    @Override
    @Transactional
    public void completeStep(ProgressId progressId) {
        LockedProgress progress = lockProgress(progressId);
        if ("completed".equals(progress.stepStatus())) {
            return;
        }
        requireInProgress(progress);
        if (progress.preconditionStepId() != null && !isStepCompleted(
                progress.instanceId(), progress.preconditionStepId())) {
            throw new IllegalStateException("선행 단계가 완료되지 않았습니다: " + progress.preconditionStepId());
        }

        jdbcTemplate.update("""
                UPDATE task_step_progress
                SET status = 'completed', completed_at = CURRENT_TIMESTAMP
                WHERE progress_id = ?
                """, progressId.value());

        String nextStepId = jdbcTemplate.query("""
                SELECT ts.step_id
                FROM task_step ts
                JOIN task_step_progress tsp ON tsp.step_id = ts.step_id
                WHERE tsp.instance_id = ? AND tsp.status <> 'completed'
                ORDER BY ts.step_order
                LIMIT 1
                """, rs -> rs.next() ? rs.getString("step_id") : null, progress.instanceId());
        if (nextStepId == null) {
            jdbcTemplate.update("""
                    UPDATE task_instance
                    SET status = 'completed', completed_at = CURRENT_TIMESTAMP, current_step_id = NULL
                    WHERE instance_id = ?
                    """, progress.instanceId());
        } else {
            jdbcTemplate.update("""
                    UPDATE task_instance SET current_step_id = ? WHERE instance_id = ?
                    """, nextStepId, progress.instanceId());
        }
    }

    @Override
    @Transactional
    public void failStep(ProgressId progressId) {
        LockedProgress progress = lockProgress(progressId);
        requireInProgress(progress);
        if ("completed".equals(progress.stepStatus())) {
            throw new IllegalStateException("완료된 단계는 실패로 바꿀 수 없습니다: " + progressId.value());
        }
        jdbcTemplate.update("""
                UPDATE task_step_progress SET status = 'failed', completed_at = NULL
                WHERE progress_id = ?
                """, progressId.value());
        jdbcTemplate.update("""
                UPDATE task_instance SET current_step_id = ? WHERE instance_id = ?
                """, progress.stepId(), progress.instanceId());
    }

    @Override
    @Transactional
    public void abandonInstance(String taskInstanceId) {
        int updated = jdbcTemplate.update("""
                UPDATE task_instance
                SET status = 'abandoned'
                WHERE instance_id = ? AND status = 'in_progress'
                """, taskInstanceId);
        if (updated == 0 && !instanceExists(taskInstanceId)) {
            throw notFound("업무 인스턴스를 찾을 수 없습니다: " + taskInstanceId);
        }
    }

    @Override
    @Transactional
    public void recordAction(ActionProgressId apId, ActionId id,
                             Map<String, Object> payload, boolean success) {
        ActionRecord action = jdbcTemplate.query("""
                SELECT ap.status
                FROM action_progress ap
                WHERE ap.action_progress_id = ? AND ap.action_id = ?
                FOR UPDATE
                """, rs -> rs.next() ? new ActionRecord(rs.getString("status")) : null,
                apId.value(), id.value());
        if (action == null) {
            throw notFound("action 진행 기록을 찾을 수 없습니다: " + apId.value());
        }
        if ("completed".equals(action.status())) {
            throw new ApiException(ErrorCode.ACTION_ALREADY_COMPLETED,
                    "이미 완료된 action입니다: " + apId.value());
        }

        String payloadJson = JSON.writeValueAsString(payload == null ? Map.of() : payload);
        jdbcTemplate.update("""
                UPDATE action_progress ap
                SET field_values = ap.field_values || COALESCE((
                        SELECT jsonb_object_agg(entry.key, entry.value)
                        FROM jsonb_each(?::jsonb) entry
                        WHERE EXISTS (
                            SELECT 1
                            FROM jsonb_array_elements(COALESCE(am.field_schema, '[]'::jsonb)) field
                            WHERE field->>'key' = entry.key
                              AND COALESCE((field->>'persist')::boolean, TRUE)
                        )
                    ), '{}'::jsonb),
                    status = ?, result = ?, completed_at = CURRENT_TIMESTAMP
                FROM action_master am
                WHERE ap.action_progress_id = ? AND ap.action_id = am.action_id
                """, payloadJson, success ? "completed" : "failed", success ? "success" : "fail", apId.value());
    }

    private void createActionProgress(String progressId, String stepId) {
        List<String> actionIds = jdbcTemplate.query("""
                SELECT action_id
                FROM (
                    SELECT action_id, 0 AS action_order FROM task_step WHERE step_id = ?
                    UNION ALL
                    SELECT action_id, 1 AS action_order FROM task_step_gate WHERE step_id = ?
                ) actions
                ORDER BY action_order, action_id
                """, (rs, rowNum) -> rs.getString("action_id"), stepId, stepId);
        for (String actionId : actionIds) {
            jdbcTemplate.update("""
                    INSERT INTO action_progress
                        (action_progress_id, step_progress_id, action_id, status, field_values, created_at)
                    SELECT ?, ?, am.action_id, 'pending',
                           COALESCE((
                               SELECT jsonb_object_agg(
                                   field->>'key',
                                   jsonb_build_object('value', NULL, 'display', NULL,
                                                      'filled_via', NULL, 'filled_at', NULL))
                               FROM jsonb_array_elements(COALESCE(am.field_schema, '[]'::jsonb)) field
                               WHERE COALESCE((field->>'persist')::boolean, TRUE)
                           ), '{}'::jsonb),
                           CURRENT_TIMESTAMP
                    FROM action_master am
                    WHERE am.action_id = ?
                    """, newId("ap_"), progressId, actionId);
        }
    }

    private LockedProgress lockProgress(ProgressId progressId) {
        LockedProgress progress = jdbcTemplate.query("""
                SELECT tsp.instance_id, tsp.step_id, tsp.status AS step_status,
                       ti.status AS instance_status, ts.precondition_step_id
                FROM task_step_progress tsp
                JOIN task_instance ti ON ti.instance_id = tsp.instance_id
                JOIN task_step ts ON ts.step_id = tsp.step_id
                WHERE tsp.progress_id = ?
                FOR UPDATE OF tsp, ti
                """, rs -> rs.next() ? new LockedProgress(
                        rs.getString("instance_id"), rs.getString("step_id"),
                        rs.getString("step_status"), rs.getString("instance_status"),
                        rs.getString("precondition_step_id")) : null,
                progressId.value());
        if (progress == null) {
            throw notFound("단계 진행 기록을 찾을 수 없습니다: " + progressId.value());
        }
        return progress;
    }

    private void requireInProgress(LockedProgress progress) {
        if (!"in_progress".equals(progress.instanceStatus())) {
            throw new IllegalStateException("진행 중인 업무가 아닙니다: " + progress.instanceId());
        }
    }

    private boolean isStepCompleted(String instanceId, String stepId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM task_step_progress
                    WHERE instance_id = ? AND step_id = ? AND status = 'completed'
                )
                """, Boolean.class, instanceId, stepId));
    }

    private boolean instanceExists(String instanceId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM task_instance WHERE instance_id = ?)",
                Boolean.class, instanceId));
    }

    private static boolean isConsultation(String taskTypeId) {
        return "FR-S-FIN-08".equals(taskTypeId)
                || "FR-S-FIN-09".equals(taskTypeId)
                || "FR-S-FIN-10".equals(taskTypeId);
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    private static ApiException notFound(String message) {
        return new ApiException(ErrorCode.NOT_FOUND, message);
    }

    private record TaskStart(String taskTypeId) {
    }

    private record StepRow(String stepId) {
    }

    private record CurrentStep(String stepId, String progressId, int stepOrder, String actionId,
                               int expectedDurationMin, String taskTypeId, String delivery,
                               String signature, String feasible) {
    }

    private record LockedProgress(String instanceId, String stepId, String stepStatus,
                                  String instanceStatus, String preconditionStepId) {
    }

    private record ActionRecord(String status) {
    }
}

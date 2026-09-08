package com.kbieum.backend.channel.master;

import com.kbieum.backend.channel.master.ChannelTask.Action;
import com.kbieum.backend.channel.master.ChannelTask.Delivery;
import com.kbieum.backend.channel.master.ChannelTask.Domain;
import com.kbieum.backend.channel.master.ChannelTask.Field;
import com.kbieum.backend.channel.master.ChannelTask.FieldType;
import com.kbieum.backend.channel.master.ChannelTask.Signature;
import com.kbieum.backend.channel.master.ChannelTask.Step;
import com.kbieum.backend.contract.action.ActionId;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChannelEvaluationRepository {

    private final JdbcTemplate jdbcTemplate;

    public EvaluationContext findContext(String taskInstanceId) {
        return jdbcTemplate.queryForObject("""
                SELECT ti.user_id, ti.task_type_id, ti.current_step_id, tt.domain, tt.name
                FROM task_instance ti
                JOIN task_type tt ON tt.task_type_id = ti.task_type_id
                WHERE ti.instance_id = ?
                """, (rs, rowNum) -> new EvaluationContext(
                rs.getString("user_id"), rs.getString("task_type_id"),
                rs.getString("current_step_id"), Domain.valueOf(rs.getString("domain")),
                rs.getString("name")), taskInstanceId);
    }

    public ChannelTask findTask(EvaluationContext context) {
        List<Step> steps = jdbcTemplate.query("""
                SELECT ts.step_id, ts.step_order, ts.precondition_step_id,
                       ts.action_id, ts.physical_delivery_method,
                       ts.document_signature_requirement, ts.expected_duration_min,
                       am.feasible, am.difficulty_weight
                FROM task_step ts
                JOIN action_master am ON am.action_id = ts.action_id
                WHERE ts.task_type_id = ?
                ORDER BY ts.step_order
                """, (rs, rowNum) -> {
            String stepId = rs.getString("step_id");
            Action action = action(rs.getString("action_id"), rs.getString("feasible"),
                    rs.getInt("difficulty_weight"));
            return new Step(stepId, rs.getInt("step_order"), rs.getString("precondition_step_id"),
                    action, findGates(stepId), delivery(rs.getString("physical_delivery_method")),
                    signature(rs.getString("document_signature_requirement")),
                    rs.getInt("expected_duration_min"));
        }, context.taskTypeId());
        return new ChannelTask(context.taskTypeId(), context.domain(), steps);
    }

    public Profile findProfile(String userId, String taskTypeId) {
        List<ProfileBase> profiles = jdbcTemplate.query("""
                SELECT signup_date, total_completed_tasks, recent_30d_frequency
                FROM personalization_profile
                WHERE user_id = ?
                """, (rs, rowNum) -> new ProfileBase(
                rs.getObject("signup_date", LocalDate.class),
                rs.getInt("total_completed_tasks"), rs.getInt("recent_30d_frequency")), userId);
        Double successRate = jdbcTemplate.query("""
                SELECT success_rate FROM task_type_success_rate
                WHERE user_id = ? AND task_type_id = ?
                """, rs -> rs.next() ? rs.getDouble(1) : null, userId, taskTypeId);
        return new Profile(profiles.isEmpty() ? null : profiles.getFirst(), successRate);
    }

    private Action action(String actionId, String feasible, int difficultyWeight) {
        return new Action(ActionId.valueOf(actionId), "Y".equals(feasible), difficultyWeight,
                jdbcTemplate.query("""
                        SELECT field ->> 'type' AS type,
                               COALESCE((field ->> 'required')::boolean, false) AS required
                        FROM action_master am
                        CROSS JOIN LATERAL jsonb_array_elements(COALESCE(am.field_schema, '[]'::jsonb)) field
                        WHERE am.action_id = ?
                        """, (rs, rowNum) -> new Field(
                        FieldType.valueOf(rs.getString("type").toUpperCase(Locale.ROOT)),
                        rs.getBoolean("required")), actionId));
    }

    private List<Action> findGates(String stepId) {
        return jdbcTemplate.query("""
                SELECT am.action_id, am.feasible, am.difficulty_weight
                FROM task_step_gate tsg
                JOIN action_master am ON am.action_id = tsg.action_id
                WHERE tsg.step_id = ?
                ORDER BY am.action_id
                """, (rs, rowNum) -> action(rs.getString("action_id"), rs.getString("feasible"),
                rs.getInt("difficulty_weight")), stepId);
    }

    private static Delivery delivery(String value) {
        return switch (value) {
            case "불필요" -> Delivery.NOT_REQUIRED;
            case "우편가능" -> Delivery.POSTAL;
            case "본인직접수령필수" -> Delivery.IN_PERSON_REQUIRED;
            default -> throw new IllegalArgumentException("알 수 없는 수령 방식: " + value);
        };
    }

    private static Signature signature(String value) {
        return switch (value) {
            case "불필요" -> Signature.NOT_REQUIRED;
            case "비대면대체가능" -> Signature.REMOTE_ALLOWED;
            case "실물서명필수" -> Signature.PHYSICAL_REQUIRED;
            default -> throw new IllegalArgumentException("알 수 없는 서명 방식: " + value);
        };
    }

    public record EvaluationContext(
            String userId, String taskTypeId, String currentStepId, Domain domain, String taskName
    ) {
    }

    public record Profile(ProfileBase base, Double successRate) {
    }

    public record ProfileBase(LocalDate signupDate, int totalCompletedTasks, int recent30dFrequency) {
    }
}

package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class JdbcTaskProgressAdapterTest {

    @Autowired
    private TaskProgressPort taskProgressPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String sessionId;

    @BeforeEach
    void 세션을_준비한다() {
        sessionId = "cs_" + UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("""
                INSERT INTO conversation_session (session_id, user_id, started_at, status)
                VALUES (?, 'user-progress-test', CURRENT_TIMESTAMP, 'active')
                """, sessionId);
    }

    @Test
    void 인스턴스를_만들면_모든_단계와_action이_pending으로_생성된다() {
        String instanceId = create(ActionId.FIN_07_REISSUE_APPLY);

        assertThat(instanceId).startsWith("ti_");
        assertThat(count("task_step_progress", "instance_id", instanceId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForList("""
                SELECT tsp.status
                FROM task_step_progress tsp
                WHERE tsp.instance_id = ?
                ORDER BY tsp.progress_id
                """, String.class, instanceId)).containsOnly("pending");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM action_progress ap
                JOIN task_step_progress tsp ON tsp.progress_id = ap.step_progress_id
                WHERE tsp.instance_id = ?
                """, Integer.class, instanceId)).isEqualTo(3);

        TaskProgressPort.StepView current = taskProgressPort.currentStep(instanceId);
        assertThat(current.stepId()).isEqualTo("st_fin_07_1");
        assertThat(current.stepOrder()).isEqualTo(1);
        assertThat(current.stepActionId()).isEqualTo(ActionId.FIN_07_REISSUE_APPLY);
        assertThat(current.requiredGates()).containsExactly(ActionId.SELF_AUTH);
        assertThat(current.inPerson()).isFalse();
        assertThat(current.expectedDurationMin()).isZero();
    }

    @Test
    void 두단계를_차례로_완료하면_현재단계가_이동하고_업무가_완료된다() {
        String instanceId = create(ActionId.FIN_07_REISSUE_APPLY);
        TaskProgressPort.StepView apply = taskProgressPort.currentStep(instanceId);

        taskProgressPort.completeStep(apply.progressId());

        TaskProgressPort.StepView pickup = taskProgressPort.currentStep(instanceId);
        assertThat(pickup.stepId()).isEqualTo("st_fin_07_2");
        assertThat(pickup.stepOrder()).isEqualTo(2);
        assertThat(pickup.stepActionId()).isEqualTo(ActionId.FIN_07_REISSUE_PICKUP);
        assertThat(pickup.requiredGates()).isEmpty();
        assertThat(pickup.inPerson()).isTrue();
        assertThat(pickup.expectedDurationMin()).isEqualTo(10);

        taskProgressPort.completeStep(pickup.progressId());

        assertThat(instance(instanceId)).containsEntry("status", "completed");
        assertThat(instance(instanceId).get("completed_at")).isNotNull();
        assertThat(instance(instanceId).get("current_step_id")).isNull();
        assertThatThrownBy(() -> taskProgressPort.currentStep(instanceId))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void 단계실패는_업무를_유지하고_같은단계를_다시_완료할수있다() {
        String instanceId = create(ActionId.FIN_04_TRANSFER);
        ProgressId progressId = taskProgressPort.currentStep(instanceId).progressId();

        taskProgressPort.failStep(progressId);

        assertThat(stepStatus(progressId)).isEqualTo("failed");
        assertThat(instance(instanceId)).containsEntry("status", "in_progress");
        assertThat(taskProgressPort.currentStep(instanceId).progressId()).isEqualTo(progressId);

        taskProgressPort.completeStep(progressId);

        assertThat(stepStatus(progressId)).isEqualTo("completed");
        assertThat(instance(instanceId)).containsEntry("status", "completed");
    }

    @Test
    void 업무중단은_완료단계를_보존하고_남은단계를_pending으로_둔다() {
        String instanceId = create(ActionId.FIN_07_REISSUE_APPLY);
        taskProgressPort.completeStep(taskProgressPort.currentStep(instanceId).progressId());

        taskProgressPort.abandonInstance(instanceId);

        assertThat(instance(instanceId)).containsEntry("status", "abandoned");
        assertThat(jdbcTemplate.queryForList("""
                SELECT tsp.status
                FROM task_step_progress tsp
                JOIN task_step ts ON ts.step_id = tsp.step_id
                WHERE tsp.instance_id = ?
                ORDER BY ts.step_order
                """, String.class, instanceId)).containsExactly("completed", "pending");
    }

    @Test
    void action기록은_스키마의_저장가능한_필드만_보존하고_단계상태는_바꾸지않는다() {
        jdbcTemplate.update("""
                UPDATE action_master
                SET field_schema = '[
                    {"key":"method","type":"enum","persist":true},
                    {"key":"pin","type":"text","persist":false}
                ]'::jsonb
                WHERE action_id = 'SELF_AUTH'
                """);
        String instanceId = create(ActionId.FIN_04_TRANSFER);
        ProgressId progressId = taskProgressPort.currentStep(instanceId).progressId();
        String actionProgressId = jdbcTemplate.queryForObject("""
                SELECT ap.action_progress_id
                FROM action_progress ap
                WHERE ap.step_progress_id = ? AND ap.action_id = 'SELF_AUTH'
                """, String.class, progressId.value());
        String initialFields = jdbcTemplate.queryForObject("""
                SELECT field_values::text FROM action_progress WHERE action_progress_id = ?
                """, String.class, actionProgressId);
        assertThat(initialFields)
                .contains("method", "filled_via", "filled_at", "display", "value")
                .doesNotContain("pin");

        taskProgressPort.recordAction(new ActionProgressId(actionProgressId), ActionId.SELF_AUTH,
                Map.of("method", "PIN", "pin", "123456", "unknown", "discard"), true);

        Map<String, Object> action = jdbcTemplate.queryForMap("""
                SELECT status, result, field_values::text AS field_values, completed_at
                FROM action_progress
                WHERE action_progress_id = ?
                """, actionProgressId);
        assertThat(action)
                .containsEntry("status", "completed")
                .containsEntry("result", "success");
        assertThat(action.get("completed_at")).isNotNull();
        assertThat((String) action.get("field_values"))
                .contains("method", "PIN")
                .doesNotContain("123456", "pin", "unknown", "discard");
        assertThat(stepStatus(progressId)).isEqualTo("pending");

        assertThatThrownBy(() -> taskProgressPort.recordAction(
                new ActionProgressId(actionProgressId), ActionId.SELF_AUTH, Map.of(), true))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.ACTION_ALREADY_COMPLETED);
    }

    @Test
    void 실패한_인증action도_단계와_업무를_pending과_in_progress로_유지한다() {
        String instanceId = create(ActionId.FIN_04_TRANSFER);
        ProgressId progressId = taskProgressPort.currentStep(instanceId).progressId();
        String actionProgressId = jdbcTemplate.queryForObject("""
                SELECT action_progress_id FROM action_progress
                WHERE step_progress_id = ? AND action_id = 'SELF_AUTH'
                """, String.class, progressId.value());

        taskProgressPort.recordAction(new ActionProgressId(actionProgressId), ActionId.SELF_AUTH,
                Map.of(), false);

        assertThat(jdbcTemplate.queryForMap("""
                SELECT status, result FROM action_progress WHERE action_progress_id = ?
                """, actionProgressId))
                .containsEntry("status", "failed")
                .containsEntry("result", "fail");
        assertThat(stepStatus(progressId)).isEqualTo("pending");
        assertThat(instance(instanceId)).containsEntry("status", "in_progress");
    }

    @Test
    void 업무단계가_아닌_action으로는_인스턴스를_만들수없다() {
        assertThatThrownBy(() -> create(ActionId.SELF_AUTH))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).code())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    private String create(ActionId actionId) {
        return taskProgressPort.createInstance("user-progress-test", sessionId, actionId);
    }

    private int count(String table, String column, String value) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Integer.class, value);
    }

    private Map<String, Object> instance(String instanceId) {
        return jdbcTemplate.queryForMap("""
                SELECT status, completed_at, current_step_id
                FROM task_instance WHERE instance_id = ?
                """, instanceId);
    }

    private String stepStatus(ProgressId progressId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM task_step_progress WHERE progress_id = ?",
                String.class, progressId.value());
    }
}

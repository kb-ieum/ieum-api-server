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
        seedSyntheticTwoStepTaskType();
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
        assertThat(current.stepId()).isEqualTo("st_test_multi_1");
        assertThat(current.stepOrder()).isEqualTo(1);
        assertThat(current.stepActionId()).isEqualTo(ActionId.FIN_07_REISSUE_APPLY);
        assertThat(current.requiredGates()).containsExactly(ActionId.SELF_AUTH);
        // FIN_07_REISSUE_APPLY는 V302 마이그레이션 이후 feasible='N'이라, 이 합성 1단계를
        // 빌려 써도 inPerson=true로 계산된다(진행 메커니즘 자체는 이 테스트의 관심사가 아니다).
        assertThat(current.inPerson()).isTrue();
        assertThat(current.expectedDurationMin()).isZero();
    }

    @Test
    void 두단계를_차례로_완료하면_현재단계가_이동하고_업무가_완료된다() {
        seedSyntheticTwoStepTaskType();
        String instanceId = create(ActionId.FIN_07_REISSUE_APPLY);
        TaskProgressPort.StepView apply = taskProgressPort.currentStep(instanceId);

        taskProgressPort.completeStep(apply.progressId());

        TaskProgressPort.StepView pickup = taskProgressPort.currentStep(instanceId);
        assertThat(pickup.stepId()).isEqualTo("st_test_multi_2");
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
        seedSyntheticTwoStepTaskType();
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

    /**
     * {@code FR-S-FIN-07}이 완전대면 1단계가 되며(2026-09-08, kb-algorithm-study/ieum-spec#2)
     * 시드에는 더 이상 2단계 이상인 {@code task_type}이 없다. 이 어댑터의 다단계 진행
     * 처리 자체는 여전히 지원해야 하므로, 이 테스트 안에서만 쓰는 합성 2단계 task_type을
     * 만들어 검증한다 — 실제 {@code st_fin_07_1}을 잠깐 비우고 그 action_id 2개
     * ({@code FIN_07_REISSUE_APPLY}·{@code FIN_07_REISSUE_PICKUP}, 둘 다 지금은 실제
     * task_step에서 미사용)를 빌려 쓴다. 클래스가 {@code @Transactional}이라 테스트가
     * 끝나면 롤백된다.
     */
    private void seedSyntheticTwoStepTaskType() {
        jdbcTemplate.update("DELETE FROM task_step_gate WHERE step_id = 'st_fin_07_1'");
        jdbcTemplate.update("DELETE FROM task_step WHERE step_id = 'st_fin_07_1'");
        jdbcTemplate.update("""
                INSERT INTO task_type (task_type_id, domain, bank_name, name)
                VALUES ('FR-TEST-MULTI', 'FIN', '국민은행', '테스트용 다단계 업무')
                """);
        jdbcTemplate.update("""
                INSERT INTO task_step
                    (step_id, task_type_id, step_order, name, precondition_step_id, action_id,
                     physical_delivery_method, document_signature_requirement, expected_duration_min)
                VALUES
                    ('st_test_multi_1', 'FR-TEST-MULTI', 1, '1단계', NULL, 'FIN_07_REISSUE_APPLY',
                     '불필요', '불필요', 0),
                    ('st_test_multi_2', 'FR-TEST-MULTI', 2, '2단계', 'st_test_multi_1', 'FIN_07_REISSUE_PICKUP',
                     '본인직접수령필수', '불필요', 10)
                """);
        jdbcTemplate.update(
                "INSERT INTO task_step_gate (step_id, action_id) VALUES ('st_test_multi_1', 'SELF_AUTH')");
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

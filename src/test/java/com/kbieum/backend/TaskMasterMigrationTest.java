package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class TaskMasterMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 업무유형_16개와_단계_17개가_시드된다() {
        assertThat(count("task_type")).isEqualTo(16);
        // FR-S-FIN-07이 완전대면 1단계가 되며(2026-09-08, kb-algorithm-study/ieum-spec#2)
        // st_fin_07_2가 없어져 17→16, 그 SELF_AUTH 게이트도 없어져 7→6.
        assertThat(count("task_step")).isEqualTo(16);
        assertThat(count("task_step_gate")).isEqualTo(6);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_type WHERE domain = 'FIN'", Integer.class)).isEqualTo(14);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_type WHERE domain = 'LIFE'", Integer.class)).isEqualTo(2);
    }

    @Test
    void 여러_단계로_구성된_업무유형은_이제_없다() {
        // FR-S-FIN-07이 유일한 다단계 업무였다 — 2026-09-08부터 완전대면 1단계로 통합됐다.
        assertThat(jdbcTemplate.queryForList("""
                SELECT task_type_id
                FROM task_step
                GROUP BY task_type_id
                HAVING COUNT(*) > 1
                """, String.class)).isEmpty();

        Map<String, Object> apply = jdbcTemplate.queryForMap("""
                SELECT step_order, precondition_step_id, action_id, expected_duration_min
                FROM task_step
                WHERE step_id = 'st_fin_07_1'
                """);
        assertThat(apply)
                .containsEntry("step_order", 1)
                .containsEntry("precondition_step_id", null)
                .containsEntry("action_id", "FIN_07_REISSUE_APPLY")
                .containsEntry("expected_duration_min", 10);
    }

    @Test
    void 조회_업무들에_SELF_AUTH가_필요하다() {
        assertThat(jdbcTemplate.queryForList("""
                SELECT step_id
                FROM task_step_gate
                WHERE action_id = 'SELF_AUTH'
                ORDER BY step_id
                """, String.class)).containsExactly(
                "st_fin_01_1", "st_fin_02_1", "st_fin_03_1", "st_fin_04_1",
                "st_fin_05_1", "st_fin_06_1");
    }

    @Test
    void 상담_업무의_예상소요시간이_명세와_같다() {
        assertDuration("FR-S-FIN-07", 10);
        assertDuration("FR-S-FIN-08", 30);
        assertDuration("FR-S-FIN-09", 45);
        assertDuration("FR-S-FIN-10", 30);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private void assertDuration(String taskTypeId, int duration) {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT expected_duration_min FROM task_step WHERE task_type_id = ?",
                Integer.class, taskTypeId)).isEqualTo(duration);
    }
}

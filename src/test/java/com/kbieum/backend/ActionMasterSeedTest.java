package com.kbieum.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이슈 #2 완료 조건: {@code V101__action_master_seed.sql}이 게이트 6행 + 업무 단계 17행을
 * 채우는지 검증한다. {@code FR-S-FIN-07}은 2026-09-08부터 완전대면 1단계다
 * ({@code V302__fin07_full_in_person.sql}, kb-algorithm-study/ieum-spec#2) — 옛 실물 수령
 * action({@code FIN_07_REISSUE_PICKUP})의 row는 {@code VIDEO_CALL}·{@code E_SIGNATURE}와
 * 같은 이유로 미사용인 채 남아 있다.
 *
 * <p>Flyway가 Testcontainers Postgres에 실제로 시드를 넣은 결과를 본다 — SQL 파싱이 아니라
 * "docker compose down -v 후에도 데모가 복구된다"는 것 자체를 검증하는 것이다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ActionMasterSeedTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 게이트_6행과_업무단계_17행이_들어간다() {
        Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM action_master", Integer.class);
        Integer gates = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM action_master WHERE family = 'GATE'", Integer.class);
        Integer taskSteps = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM action_master WHERE family = 'TASK_STEP'", Integer.class);

        assertThat(total).isEqualTo(23);
        assertThat(gates).isEqualTo(6);
        assertThat(taskSteps).isEqualTo(17);
    }

    @Test
    void FIN_07_REISSUE_APPLY는_완전대면이고_PICKUP은_미사용으로_남아있다() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT action_id FROM action_master WHERE action_id LIKE 'FIN_07_%' ORDER BY action_id",
                String.class))
                .containsExactly("FIN_07_REISSUE_APPLY", "FIN_07_REISSUE_PICKUP");

        var apply = jdbcTemplate.queryForMap(
                "SELECT feasible, failure_mode FROM action_master WHERE action_id = 'FIN_07_REISSUE_APPLY'");
        assertThat(apply).containsEntry("feasible", "N").containsEntry("failure_mode", null);

        // FIN_07_REISSUE_PICKUP은 어떤 task_step에서도 더 이상 참조되지 않는다.
        Integer pickupUsages = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM task_step WHERE action_id = 'FIN_07_REISSUE_PICKUP'", Integer.class);
        assertThat(pickupUsages).isZero();
    }

    @Test
    void 게이트_난이도와_기본소요시간이_상수_문서와_1대1이다() {
        assertGate("SELF_AUTH", 2, 15, "sync_4xx", "Y");
        assertGate("PHONE_VERIFY", 5, 60, "sync_4xx", "Y");
        assertGate("PLACE_SEARCH", 0, 45, "envelope", "Y");
        assertGate("CERT_AUTH", 8, 120, null, "N");
        assertGate("VIDEO_CALL", 9, 180, null, "N");
        assertGate("E_SIGNATURE", 7, 40, null, "N");
    }

    private void assertGate(String actionId, int difficultyWeight, int defaultDurationSec, String failureMode, String feasible) {
        var row = jdbcTemplate.queryForMap(
                "SELECT difficulty_weight, default_duration_sec, failure_mode, feasible FROM action_master WHERE action_id = ?",
                actionId);

        assertThat(row.get("difficulty_weight")).isEqualTo(difficultyWeight);
        assertThat(row.get("default_duration_sec")).isEqualTo(defaultDurationSec);
        assertThat(row.get("failure_mode")).isEqualTo(failureMode);
        assertThat(row.get("feasible")).isEqualTo(feasible);
    }
}

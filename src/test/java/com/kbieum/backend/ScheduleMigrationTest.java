package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ScheduleMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 시각이_없는_생활일정과_알림이력을_저장할수있다() {
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time, source)
                VALUES (?, ?, ?, ?, ?, NULL, 'manual')
                """, "sc_test", "user_test", "병원", "정형외과 방문",
                LocalDate.of(2099, 9, 15));
        jdbcTemplate.update("""
                INSERT INTO schedule_notification (notification_id, schedule_id, sent_at)
                VALUES ('sn_test', 'sc_test', CURRENT_TIMESTAMP)
                """);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM life_schedule ls
                JOIN schedule_notification sn ON sn.schedule_id = ls.schedule_id
                WHERE ls.schedule_id = 'sc_test'
                  AND ls.event_time IS NULL
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void 일정을_삭제하면_알림이력도_함께삭제된다() {
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, source)
                VALUES ('sc_delete', 'user_test', '병원', '병원', CURRENT_DATE, 'manual')
                """);
        jdbcTemplate.update("""
                INSERT INTO schedule_notification (notification_id, schedule_id)
                VALUES ('sn_delete', 'sc_delete')
                """);

        jdbcTemplate.update("DELETE FROM life_schedule WHERE schedule_id = 'sc_delete'");

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM schedule_notification WHERE schedule_id = 'sc_delete'
                """, Integer.class)).isZero();
    }
}

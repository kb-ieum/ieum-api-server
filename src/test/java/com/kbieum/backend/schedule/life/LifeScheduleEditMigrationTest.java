package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LifeScheduleEditMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void LIFE_04는_수정삭제_작업과_변경필드를_제공한다() {
        String fieldSchema = jdbcTemplate.queryForObject(
                "SELECT field_schema::text FROM action_master WHERE action_id = 'LIFE_04_SCHEDULE_EDIT'",
                String.class);

        assertThat(fieldSchema)
                .containsSubsequence("schedule", "operation", "title", "date", "time", "place")
                .contains("\"operation\"")
                .contains("\"choice\"");
    }
}

package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PlaceSearchMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void PLACE_SEARCH는_selected_org_id_필드만_사용한다() {
        String fieldSchema = jdbcTemplate.queryForObject(
                "SELECT field_schema::text FROM action_master WHERE action_id = 'PLACE_SEARCH'",
                String.class);

        assertThat(fieldSchema).contains("selected_org_id").doesNotContain("candidate");
    }
}

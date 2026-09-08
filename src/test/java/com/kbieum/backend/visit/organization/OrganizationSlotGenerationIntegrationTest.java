package com.kbieum.backend.visit.organization;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class OrganizationSlotGenerationIntegrationTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrganizationSlotGenerationRepository repository;

    @Test
    void 주간일정에서_슬롯을_생성하고_재실행해도_중복하거나_수량을_초기화하지_않는다() {
        jdbcTemplate.update("DELETE FROM org_slot");
        jdbcTemplate.update("DELETE FROM org_weekly_schedule");
        jdbcTemplate.update("""
                INSERT INTO org_weekly_schedule
                    (schedule_id, org_id, day_of_week, start_time, end_time,
                     assigned_staff_count, slot_unit_minutes, capacity_per_slot)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, "ws_generation_test", "org_1", 0,
                LocalTime.of(9, 0), LocalTime.of(16, 0), 1, 30, 2);
        OrganizationSlotGenerator generator = new OrganizationSlotGenerator(
                repository,
                Clock.fixed(Instant.parse("2026-09-06T15:00:00Z"), SEOUL),
                1,
                SEOUL,
                LocalTime.of(12, 0),
                LocalTime.of(13, 0));

        assertThat(generator.generateUpcomingSlots()).isEqualTo(12);
        jdbcTemplate.update("""
                UPDATE org_slot
                SET available_count = 1
                WHERE schedule_id = ? AND slot_date = ? AND start_time = ?
                """, "ws_generation_test", LocalDate.of(2026, 9, 7), LocalTime.of(9, 0));

        assertThat(generator.generateUpcomingSlots()).isZero();
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM org_slot
                WHERE schedule_id = ? AND slot_date = ?
                """, Integer.class, "ws_generation_test", LocalDate.of(2026, 9, 7))).isEqualTo(12);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT available_count FROM org_slot
                WHERE schedule_id = ? AND slot_date = ? AND start_time = ?
                """, Integer.class, "ws_generation_test", LocalDate.of(2026, 9, 7),
                LocalTime.of(9, 0))).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM org_slot
                WHERE schedule_id = ? AND slot_date = ?
                  AND start_time < '13:00' AND end_time > '12:00'
                """, Integer.class, "ws_generation_test", LocalDate.of(2026, 9, 7))).isZero();
    }
}

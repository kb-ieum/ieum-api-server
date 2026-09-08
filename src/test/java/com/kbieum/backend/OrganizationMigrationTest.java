package com.kbieum.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class OrganizationMigrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 울진_방문시나리오의_지점이_좌표와_함께_시드된다() {
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM organization o
                JOIN place p ON p.place_id = o.place_id
                WHERE o.org_id = 'org_1'
                  AND p.address <> ''
                  AND p.lat IS NOT NULL
                  AND p.lng IS NOT NULL
                """, Integer.class)).isEqualTo(1);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT o.name
                FROM organization o
                WHERE o.org_id = 'org_1'
                """, String.class)).isEqualTo("KB국민은행 울진지점");
    }

    @Test
    void 울진지점의_주간일정이_월요일0부터_금요일4까지_시드된다() {
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM org_weekly_schedule
                WHERE org_id = 'org_1'
                  AND day_of_week BETWEEN 0 AND 4
                  AND start_time = '09:00'
                  AND end_time = '16:00'
                  AND assigned_staff_count = 2
                  AND slot_unit_minutes = 30
                  AND capacity_per_slot = 2
                """, Integer.class)).isEqualTo(5);

        assertThat(jdbcTemplate.queryForList("""
                SELECT day_of_week
                FROM org_weekly_schedule
                WHERE org_id = 'org_1'
                ORDER BY day_of_week
                """, Integer.class)).containsExactly(0, 1, 2, 3, 4);
    }

    @Test
    void 지점과_예약슬롯_테이블이_명세의_관계로_연결된다() {
        jdbcTemplate.update("""
                INSERT INTO place (place_id, name, address, lat, lng)
                VALUES (?, ?, ?, ?, ?)
                """, "test-place", "테스트 장소", "테스트 주소", 37.5, 127.0);
        jdbcTemplate.update("""
                INSERT INTO organization (org_id, org_type, name, place_id)
                VALUES (?, ?, ?, ?)
                """, "org_test", "bank_branch", "테스트 지점", "test-place");
        jdbcTemplate.update("""
                INSERT INTO org_weekly_schedule
                    (schedule_id, org_id, day_of_week, start_time, end_time,
                     assigned_staff_count, slot_unit_minutes, capacity_per_slot)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, "test-weekly-schedule", "org_test", 1,
                LocalTime.of(9, 0), LocalTime.of(16, 0), 2, 30, 2);
        jdbcTemplate.update("""
                INSERT INTO org_slot
                    (slot_id, org_id, schedule_id, slot_date, start_time, end_time,
                     capacity, available_count)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, "sl_test", "org_test", "test-weekly-schedule",
                LocalDate.of(2026, 9, 15), LocalTime.of(9, 0), LocalTime.of(9, 30), 2, 2);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM org_slot os
                JOIN organization o ON o.org_id = os.org_id
                JOIN place p ON p.place_id = o.place_id
                JOIN org_weekly_schedule ws ON ws.schedule_id = os.schedule_id
                WHERE os.slot_id = 'sl_test'
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void 확정예약은_대면단계와_점유슬롯에_연결된다() {
        jdbcTemplate.update("""
                INSERT INTO conversation_session (session_id, user_id, started_at, status)
                VALUES ('cs_reservation_migration', 'user-reservation-migration', CURRENT_TIMESTAMP, 'active')
                """);
        jdbcTemplate.update("""
                INSERT INTO task_instance
                    (instance_id, user_id, task_type_id, session_id, status, created_at, current_step_id)
                VALUES ('ti_reservation_migration', 'user-reservation-migration', 'FR-S-FIN-09',
                        'cs_reservation_migration', 'in_progress', CURRENT_TIMESTAMP, 'st_fin_09_1')
                """);
        jdbcTemplate.update("""
                INSERT INTO task_step_progress (progress_id, instance_id, step_id, status)
                VALUES ('pg_reservation_migration', 'ti_reservation_migration', 'st_fin_09_1', 'pending')
                """);
        jdbcTemplate.update("""
                INSERT INTO org_slot
                    (slot_id, org_id, slot_date, start_time, end_time, capacity, available_count)
                VALUES ('sl_reservation_migration', 'org_1', CURRENT_DATE,
                        '09:00', '09:30', 2, 2)
                """);
        jdbcTemplate.update("""
                INSERT INTO reservation
                    (reservation_id, user_id, step_progress_id, business_type, status,
                     reserved_at, visit_datetime, optimized_yn, companion_yn)
                VALUES ('rs_reservation_migration', 'user-reservation-migration',
                        'pg_reservation_migration', 'FR-S-FIN-09', 'reserved',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, FALSE, FALSE)
                """);
        jdbcTemplate.update("""
                INSERT INTO reservation_slot (reservation_id, slot_id, slot_order)
                VALUES ('rs_reservation_migration', 'sl_reservation_migration', 0)
                """);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM reservation r
                JOIN task_step_progress tsp ON tsp.progress_id = r.step_progress_id
                JOIN reservation_slot rs ON rs.reservation_id = r.reservation_id
                JOIN org_slot os ON os.slot_id = rs.slot_id
                WHERE r.reservation_id = 'rs_reservation_migration'
                  AND rs.slot_order = 0
                """, Integer.class)).isEqualTo(1);
    }

}

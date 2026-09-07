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
    void 지역소외_방문시나리오의_지점_3곳이_좌표와_함께_시드된다() {
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM organization o
                JOIN place p ON p.place_id = o.place_id
                WHERE o.org_id IN ('org_1', 'org_2', 'org_3')
                  AND p.address <> ''
                  AND p.lat IS NOT NULL
                  AND p.lng IS NOT NULL
                """, Integer.class)).isEqualTo(3);

        assertThat(jdbcTemplate.queryForObject("""
                SELECT o.name
                FROM organization o
                WHERE o.org_id = 'org_2'
                """, String.class)).isEqualTo("KB국민은행 동해지점");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT o.name
                FROM organization o
                WHERE o.org_id = 'org_3'
                """, String.class)).isEqualTo("KB국민은행 영주지점");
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

}

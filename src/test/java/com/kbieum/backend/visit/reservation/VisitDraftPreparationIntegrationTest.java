package com.kbieum.backend.visit.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.visit.api.ReservationDraftResponse;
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
class VisitDraftPreparationIntegrationTest {

    private static final String USER_ID = "user_visit_flow";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private VisitDraftPreparationService service;

    @Test
    void 거주지_초안부터_생활일정_인근지점_최적화와_확인응답까지_연결한다() {
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Seoul"));
        prepareTask();
        prepareOrganizationsAndSlots(date);
        prepareLifeSchedule(date);

        ReservationDraft result = service.prepare(
                "cs_visit_flow", "ti_visit_flow", new ProgressId("pg_visit_flow"),
                37.0, 127.0).orElseThrow();
        ReservationDraftResponse response = ReservationDraftResponse.from(result);

        assertThat(result.orgId()).isEqualTo("org_schedule");
        assertThat(result.slotId()).isEqualTo("sl_schedule_1000");
        assertThat(result.source()).isEqualTo("visit03_optimized");
        assertThat(result.optimizationReason()).contains("병원");
        assertThat(response.draft().source()).isEqualTo("visit03_optimized");
        assertThat(response.draft().optimizationReason()).contains("병원");
    }

    private void prepareTask() {
        jdbcTemplate.update("""
                INSERT INTO conversation_session (session_id, user_id, started_at, status)
                VALUES ('cs_visit_flow', ?, CURRENT_TIMESTAMP, 'active')
                """, USER_ID);
        jdbcTemplate.update("""
                INSERT INTO task_instance
                    (instance_id, user_id, task_type_id, session_id, status, created_at, current_step_id)
                VALUES ('ti_visit_flow', ?, 'FR-S-FIN-09', 'cs_visit_flow',
                        'in_progress', CURRENT_TIMESTAMP, 'st_fin_09_1')
                """, USER_ID);
        jdbcTemplate.update("""
                INSERT INTO task_step_progress (progress_id, instance_id, step_id, status)
                VALUES ('pg_visit_flow', 'ti_visit_flow', 'st_fin_09_1', 'pending')
                """);
    }

    private void prepareOrganizationsAndSlots(LocalDate date) {
        jdbcTemplate.update("""
                INSERT INTO place (place_id, name, address, lat, lng) VALUES
                    ('pl_home', '거주지 인근 지점', '거주지 인근', 37.001, 127.001),
                    ('pl_schedule', '일정 인근 지점', '일정 인근', 37.0201, 127.0201)
                """);
        jdbcTemplate.update("""
                INSERT INTO organization (org_id, org_type, name, place_id) VALUES
                    ('org_home', 'bank_branch', '거주지 인근 지점', 'pl_home'),
                    ('org_schedule', 'bank_branch', '일정 인근 지점', 'pl_schedule')
                """);
        insertSlot("sl_home_0900", "org_home", date, LocalTime.of(9, 0));
        insertSlot("sl_home_0930", "org_home", date, LocalTime.of(9, 30));
        insertSlot("sl_schedule_1000", "org_schedule", date, LocalTime.of(10, 0));
        insertSlot("sl_schedule_1030", "org_schedule", date, LocalTime.of(10, 30));
    }

    private void prepareLifeSchedule(LocalDate date) {
        jdbcTemplate.update("""
                INSERT INTO address (address_id, address_text, lat, lng)
                VALUES ('ad_hospital_flow', '병원', 37.02, 127.02)
                """);
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time, source, address_id)
                VALUES ('sc_hospital_flow', ?, '병원', '병원', ?, '10:20', 'manual', 'ad_hospital_flow')
                """, USER_ID, date);
    }

    private void insertSlot(String slotId, String orgId, LocalDate date, LocalTime start) {
        jdbcTemplate.update("""
                INSERT INTO org_slot
                    (slot_id, org_id, slot_date, start_time, end_time, capacity, available_count)
                VALUES (?, ?, ?, ?, ?, 2, 2)
                """, slotId, orgId, date, start, start.plusMinutes(30));
    }
}

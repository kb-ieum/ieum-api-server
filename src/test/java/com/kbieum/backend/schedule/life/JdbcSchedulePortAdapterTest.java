package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import com.kbieum.backend.contract.port.SchedulePort;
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
class JdbcSchedulePortAdapterTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SchedulePort schedulePort;

    @Test
    void 같은날_좌표가_있는_방문일정만_반환한다() {
        jdbcTemplate.update("""
                INSERT INTO address (address_id, address_text, lat, lng)
                VALUES ('ad_schedule_port', '테스트 병원', 36.9937250, 129.4015256),
                       ('ad_without_coordinate', '좌표 없는 장소', NULL, NULL)
                """);
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time,
                     source, address_id)
                VALUES
                    ('sc_with_location', 'user_schedule_port', '병원', '하나로내과',
                     '2026-09-15', NULL, 'manual', 'ad_schedule_port'),
                    ('sc_without_location', 'user_schedule_port', '병원', '좌표 없는 병원',
                     '2026-09-15', '10:00', 'manual', 'ad_without_coordinate'),
                    ('sc_without_address', 'user_schedule_port', '생일', '생일',
                     '2026-09-15', NULL, 'manual', NULL),
                    ('sc_other_day', 'user_schedule_port', '병원', '다른 날 병원',
                     '2026-09-16', NULL, 'manual', 'ad_schedule_port')
                """);

        assertThat(schedulePort.findWithAddressOn(
                "user_schedule_port", LocalDate.of(2026, 9, 15)))
                .containsExactly(new SchedulePort.ScheduleView(
                        "sc_with_location", "하나로내과", LocalDate.of(2026, 9, 15),
                        null, 36.9937250, 129.4015256));
    }
}

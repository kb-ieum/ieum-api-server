package com.kbieum.backend.schedule.life;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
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
class LifeScheduleRepositoryTest {

    @Autowired
    private LifeScheduleRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 수동일정을_등록하고_같은ID의_재호출은_중복생성하지않는다() {
        LifeSchedule first = repository.createManual(
                "sc_action", "user_schedule", "병원", LocalDate.of(2099, 9, 15),
                LocalTime.of(15, 0), "ad_hospital");
        LifeSchedule retried = repository.createManual(
                "sc_action", "user_schedule", "바뀌면 안 됨", LocalDate.of(2099, 9, 16),
                null, null);

        assertThat(first.source()).isEqualTo("manual");
        assertThat(first.category()).isEqualTo("병원");
        assertThat(first.addressId()).isEqualTo("ad_hospital");
        assertThat(retried.title()).isEqualTo("병원");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM life_schedule WHERE schedule_id = 'sc_action'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void 일정은_날짜와_시각순으로_조회되고_시각없는일정은_같은날의_뒤에온다() {
        insert("sc_no_time", "병원", "병원", LocalDate.of(2099, 9, 15), null, "manual");
        insert("sc_morning", "약속", "경조사", LocalDate.of(2099, 9, 15),
                LocalTime.of(10, 0), "manual");

        assertThat(repository.findAll("user_schedule", LocalDate.of(2099, 9, 15)))
                .extracting(LifeSchedule::scheduleId)
                .containsExactly("sc_morning", "sc_no_time");
    }

    @Test
    void 자동감지일정을_수정하면_manual로_변경한다() {
        insert("sc_auto", "카드값 결제일", "카드값",
                LocalDate.of(2099, 9, 15), null, "auto");

        LifeSchedule updated = repository.update(
                "user_schedule", "sc_auto", "카드 결제", "카드값",
                LocalDate.of(2099, 9, 16), LocalTime.of(15, 0), null);

        assertThat(updated.source()).isEqualTo("manual");
        assertThat(updated.title()).isEqualTo("카드 결제");
        assertThat(updated.eventDate()).isEqualTo(LocalDate.of(2099, 9, 16));
        assertThat(updated.eventTime()).isEqualTo(LocalTime.of(15, 0));
    }

    private void insert(
            String id,
            String title,
            String category,
            LocalDate date,
            LocalTime time,
            String source
    ) {
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time, source)
                VALUES (?, 'user_schedule', ?, ?, ?, ?, ?)
                """, id, category, title, date, time, source);
    }
}

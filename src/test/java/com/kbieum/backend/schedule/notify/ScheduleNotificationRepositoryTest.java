package com.kbieum.backend.schedule.notify;

import static org.assertj.core.api.Assertions.assertThat;

import com.kbieum.backend.TestcontainersConfiguration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ScheduleNotificationRepositoryTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ScheduleNotificationRepository repository;

    @Test
    void 날짜범위의_일정을_시간순으로_조회한다() {
        insertSchedule("sc_later", "2099-09-15", "15:00");
        insertSchedule("sc_earlier", "2099-09-15", "09:00");
        insertSchedule("sc_outside", "2099-09-16", null);

        assertThat(repository.findSchedulesBetween(
                LocalDate.of(2099, 9, 15), LocalDate.of(2099, 9, 15)))
                .extracting(NotificationSchedule::scheduleId)
                .containsExactly("sc_earlier", "sc_later");
    }

    @Test
    void 같은_알림아이디의_발송이력은_한번만_기록한다() {
        insertSchedule("sc_record", "2099-09-15", null);
        ScheduledNotification notification = new ScheduledNotification(
                "sn_same", "schedule_reminder", "sc_record", "user_test", "병원",
                OffsetDateTime.parse("2099-09-15T09:00:00+09:00"),
                NotificationTrigger.SAME_DAY);

        assertThat(repository.recordSent(
                notification, OffsetDateTime.parse("2099-09-15T09:00:01+09:00"))).isTrue();
        assertThat(repository.recordSent(
                notification, OffsetDateTime.parse("2099-09-15T09:00:02+09:00"))).isFalse();
        assertThat(repository.wasSent("sn_same")).isTrue();
    }

    private void insertSchedule(String id, String date, String time) {
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time, source)
                VALUES (?, 'user_test', '병원', '병원 방문', ?::date, ?::time, 'manual')
                """, id, date, time);
    }
}

package com.kbieum.backend.schedule.notify;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ScheduleNotificationRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<NotificationSchedule> findSchedulesBetween(LocalDate from, LocalDate to) {
        return jdbcTemplate.query("""
                SELECT schedule_id, user_id, title, category, event_date, event_time
                FROM life_schedule
                WHERE event_date BETWEEN ? AND ?
                ORDER BY event_date, event_time NULLS LAST, schedule_id
                """, (rs, rowNum) -> new NotificationSchedule(
                rs.getString("schedule_id"),
                rs.getString("user_id"),
                rs.getString("title"),
                rs.getString("category"),
                rs.getObject("event_date", LocalDate.class),
                rs.getObject("event_time", java.time.LocalTime.class)
        ), from, to);
    }

    public boolean wasSent(String notificationId) {
        Boolean sent = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM schedule_notification WHERE notification_id = ?
                )
                """, Boolean.class, notificationId);
        return Boolean.TRUE.equals(sent);
    }

    public boolean recordSent(ScheduledNotification notification, OffsetDateTime sentAt) {
        return jdbcTemplate.update("""
                INSERT INTO schedule_notification (notification_id, schedule_id, sent_at)
                VALUES (?, ?, ?)
                ON CONFLICT (notification_id) DO NOTHING
                """, notification.notificationId(), notification.scheduleId(), sentAt) == 1;
    }
}

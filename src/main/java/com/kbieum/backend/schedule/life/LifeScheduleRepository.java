package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LifeScheduleRepository {

    private final JdbcTemplate jdbcTemplate;

    public LifeSchedule createManual(
            String scheduleId,
            String userId,
            String title,
            LocalDate eventDate,
            LocalTime eventTime,
            String addressId
    ) {
        jdbcTemplate.update("""
                INSERT INTO life_schedule
                    (schedule_id, user_id, category, title, event_date, event_time,
                     source, address_id)
                VALUES (?, ?, ?, ?, ?, ?, 'manual', ?)
                ON CONFLICT (schedule_id) DO NOTHING
                """, scheduleId, userId, title, title, eventDate, eventTime, addressId);
        return findById(userId, scheduleId);
    }

    public List<LifeSchedule> findAll(String userId, LocalDate from) {
        return jdbcTemplate.query("""
                SELECT ls.schedule_id, ls.user_id, ls.category, ls.title,
                       ls.event_date, ls.event_time, ls.source, ls.account_id,
                       ls.address_id, ls.created_at,
                       EXISTS (
                           SELECT 1 FROM schedule_notification sn
                           WHERE sn.schedule_id = ls.schedule_id
                       ) AS notification_sent
                FROM life_schedule ls
                WHERE ls.user_id = ? AND ls.event_date >= ?
                ORDER BY ls.event_date, ls.event_time NULLS LAST, ls.schedule_id
                """, (rs, rowNum) -> map(rs), userId, from);
    }

    public LifeSchedule findById(String userId, String scheduleId) {
        List<LifeSchedule> rows = jdbcTemplate.query("""
                SELECT ls.schedule_id, ls.user_id, ls.category, ls.title,
                       ls.event_date, ls.event_time, ls.source, ls.account_id,
                       ls.address_id, ls.created_at,
                       EXISTS (
                           SELECT 1 FROM schedule_notification sn
                           WHERE sn.schedule_id = ls.schedule_id
                       ) AS notification_sent
                FROM life_schedule ls
                WHERE ls.user_id = ? AND ls.schedule_id = ?
                """, (rs, rowNum) -> map(rs), userId, scheduleId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "생활 일정을 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    public LifeSchedule update(
            String userId,
            String scheduleId,
            String title,
            String category,
            LocalDate eventDate,
            LocalTime eventTime,
            String addressId
    ) {
        int updated = jdbcTemplate.update("""
                UPDATE life_schedule
                SET title = ?, category = ?, event_date = ?, event_time = ?,
                    address_id = ?, source = 'manual'
                WHERE schedule_id = ? AND user_id = ?
                """, title, category, eventDate, eventTime, addressId, scheduleId, userId);
        if (updated == 0) {
            throw new ApiException(ErrorCode.NOT_FOUND, "생활 일정을 찾을 수 없습니다");
        }
        return findById(userId, scheduleId);
    }

    public void delete(String userId, String scheduleId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM life_schedule WHERE schedule_id = ? AND user_id = ?",
                scheduleId, userId);
        if (deleted == 0) {
            throw new ApiException(ErrorCode.NOT_FOUND, "생활 일정을 찾을 수 없습니다");
        }
    }

    private static LifeSchedule map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new LifeSchedule(
                rs.getString("schedule_id"),
                rs.getString("user_id"),
                rs.getString("category"),
                rs.getString("title"),
                rs.getObject("event_date", LocalDate.class),
                rs.getObject("event_time", LocalTime.class),
                rs.getString("source"),
                rs.getString("account_id"),
                rs.getString("address_id"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getBoolean("notification_sent")
        );
    }
}

package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.port.SchedulePort;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class JdbcSchedulePortAdapter implements SchedulePort {

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional(readOnly = true)
    public List<ScheduleView> findWithAddressOn(String userId, LocalDate date) {
        return jdbcTemplate.query("""
                SELECT ls.schedule_id, ls.title, ls.event_date, ls.event_time,
                       a.lat, a.lng
                FROM life_schedule ls
                JOIN address a ON a.address_id = ls.address_id
                WHERE ls.user_id = ?
                  AND ls.event_date = ?
                  AND ls.address_id IS NOT NULL
                  AND a.lat IS NOT NULL
                  AND a.lng IS NOT NULL
                ORDER BY ls.event_time NULLS LAST, ls.schedule_id
                """, (resultSet, rowNumber) -> new ScheduleView(
                resultSet.getString("schedule_id"),
                resultSet.getString("title"),
                resultSet.getObject("event_date", LocalDate.class),
                resultSet.getObject("event_time", LocalTime.class),
                resultSet.getDouble("lat"),
                resultSet.getDouble("lng")
        ), userId, date);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UpcomingScheduleView> findUpcoming(String userId, LocalDate from) {
        return jdbcTemplate.query("""
                SELECT schedule_id, title, event_date, event_time
                FROM life_schedule
                WHERE user_id = ? AND event_date >= ?
                ORDER BY event_date, event_time NULLS LAST, schedule_id
                """, (resultSet, rowNumber) -> new UpcomingScheduleView(
                resultSet.getString("schedule_id"),
                resultSet.getString("title"),
                resultSet.getObject("event_date", LocalDate.class),
                resultSet.getObject("event_time", LocalTime.class)
        ), userId, from);
    }
}

package com.kbieum.backend.visit.organization;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrganizationSlotGenerationRepository {

    private final JdbcTemplate jdbcTemplate;

    public List<WeeklyScheduleTemplate> findWeeklySchedules() {
        return jdbcTemplate.query("""
                SELECT schedule_id, org_id, day_of_week, start_time, end_time,
                       slot_unit_minutes, capacity_per_slot
                FROM org_weekly_schedule
                ORDER BY org_id, day_of_week, start_time, schedule_id
                """, (resultSet, rowNumber) -> new WeeklyScheduleTemplate(
                resultSet.getString("schedule_id"),
                resultSet.getString("org_id"),
                resultSet.getInt("day_of_week"),
                resultSet.getObject("start_time", LocalTime.class),
                resultSet.getObject("end_time", LocalTime.class),
                resultSet.getInt("slot_unit_minutes"),
                resultSet.getInt("capacity_per_slot")
        ));
    }

    public boolean insertIfAbsent(String slotId, WeeklyScheduleTemplate schedule,
                                  LocalDate slotDate, LocalTime startTime, LocalTime endTime) {
        return jdbcTemplate.update("""
                INSERT INTO org_slot
                    (slot_id, org_id, schedule_id, slot_date, start_time, end_time,
                     capacity, available_count)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (slot_id) DO NOTHING
                """, slotId, schedule.orgId(), schedule.scheduleId(), slotDate,
                startTime, endTime, schedule.capacityPerSlot(), schedule.capacityPerSlot()) == 1;
    }
}

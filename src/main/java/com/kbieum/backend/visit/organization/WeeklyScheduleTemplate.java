package com.kbieum.backend.visit.organization;

import java.time.LocalTime;

public record WeeklyScheduleTemplate(
        String scheduleId,
        String orgId,
        int dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        int slotUnitMinutes,
        int capacityPerSlot
) {
}

package com.kbieum.backend.schedule.life;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

public record LifeSchedule(
        String scheduleId,
        String userId,
        String category,
        String title,
        LocalDate eventDate,
        LocalTime eventTime,
        String source,
        String accountId,
        String addressId,
        OffsetDateTime createdAt,
        boolean notificationSent
) {
}

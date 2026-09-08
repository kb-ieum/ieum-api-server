package com.kbieum.backend.schedule.notify;

import java.time.LocalDate;
import java.time.LocalTime;

/** 알림 계산에 필요한 LIFE_SCHEDULE의 최소 조회 모델. */
public record NotificationSchedule(
        String scheduleId,
        String userId,
        String title,
        String category,
        LocalDate eventDate,
        LocalTime eventTime
) {
}

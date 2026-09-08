package com.kbieum.backend.schedule.notify;

import java.time.OffsetDateTime;

/** FCM 연동 어댑터에 넘길 일정 알림 명령. */
public record ScheduledNotification(
        String notificationId,
        String type,
        String scheduleId,
        String userId,
        String title,
        OffsetDateTime scheduledAt,
        NotificationTrigger trigger
) {
}

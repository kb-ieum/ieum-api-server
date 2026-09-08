package com.kbieum.backend.schedule.notify;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 도래한 일정 알림을 전송하고 성공한 건만 발송 이력으로 남긴다.
 * 실제 주기 실행과 FCM 연결은 기기 토큰 조회 경로가 준비된 뒤 이 진입점을 호출한다.
 */
@Service
@RequiredArgsConstructor
public class ScheduleNotificationProcessor {

    private final ScheduleNotificationRepository repository;
    private final ScheduleNotificationPolicy policy;

    public int processDue(OffsetDateTime now, ScheduleNotificationSender sender) {
        OffsetDateTime runAt = now.atZoneSameInstant(ScheduleNotificationPolicy.SEOUL)
                .toOffsetDateTime().truncatedTo(ChronoUnit.MINUTES);
        LocalDate from = runAt.toLocalDate();
        LocalDate to = from.plusDays(Math.max(1, policy.financialLeadDays()));
        List<ScheduledNotification> due = repository.findSchedulesBetween(from, to).stream()
                .flatMap(schedule -> policy.plan(schedule).stream())
                .filter(notification -> notification.scheduledAt().isEqual(runAt))
                .filter(notification -> !repository.wasSent(notification.notificationId()))
                .toList();

        int sent = 0;
        for (ScheduledNotification notification : due) {
            sender.send(notification);
            if (repository.recordSent(notification, runAt)) {
                sent++;
            }
        }
        return sent;
    }
}

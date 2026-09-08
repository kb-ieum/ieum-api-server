package com.kbieum.backend.schedule.notify;

import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** LIFE-02 알림 시각을 계산하는 순수 정책. */
@Component
public class ScheduleNotificationPolicy {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final String TYPE = "schedule_reminder";

    private static final Set<String> FINANCIAL_CATEGORIES = Set.of(
            "연금", "카드값", "공과금", "예적금만기", "대출상환", "보험료");

    private final LocalTime dailySendAt;
    private final long financialLeadDays;
    private final long personalLeadMinutes;

    public ScheduleNotificationPolicy(
            @Value("${app.notify.daily-send-at}") LocalTime dailySendAt,
            @Value("${app.notify.financial-lead-days}") long financialLeadDays,
            @Value("${app.notify.personal-lead-minutes}") long personalLeadMinutes
    ) {
        this.dailySendAt = dailySendAt;
        this.financialLeadDays = financialLeadDays;
        this.personalLeadMinutes = personalLeadMinutes;
    }

    public List<ScheduledNotification> plan(NotificationSchedule schedule) {
        List<Occurrence> occurrences = new ArrayList<>();
        if (FINANCIAL_CATEGORIES.contains(schedule.category())) {
            occurrences.add(new Occurrence(
                    atDailyTime(schedule.eventDate().minusDays(financialLeadDays)),
                    NotificationTrigger.DAY_BEFORE));
        }
        occurrences.add(new Occurrence(
                atDailyTime(schedule.eventDate()), NotificationTrigger.SAME_DAY));
        if (!FINANCIAL_CATEGORIES.contains(schedule.category()) && schedule.eventTime() != null) {
            occurrences.add(new Occurrence(
                    schedule.eventDate().atTime(schedule.eventTime()).atZone(SEOUL)
                            .minusMinutes(personalLeadMinutes).toOffsetDateTime(),
                    NotificationTrigger.ONE_HOUR_BEFORE));
        }

        LinkedHashMap<OffsetDateTime, NotificationTrigger> distinct = new LinkedHashMap<>();
        occurrences.forEach(occurrence -> distinct.putIfAbsent(
                occurrence.scheduledAt().truncatedTo(ChronoUnit.MINUTES), occurrence.trigger()));
        return distinct.entrySet().stream()
                .map(entry -> notification(schedule, entry.getKey(), entry.getValue()))
                .toList();
    }

    public long financialLeadDays() {
        return financialLeadDays;
    }

    private OffsetDateTime atDailyTime(java.time.LocalDate date) {
        return date.atTime(dailySendAt).atZone(SEOUL).toOffsetDateTime();
    }

    private static ScheduledNotification notification(
            NotificationSchedule schedule,
            OffsetDateTime scheduledAt,
            NotificationTrigger trigger
    ) {
        String source = schedule.scheduleId() + "|" + scheduledAt.toInstant();
        String id = "sn_" + UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
        return new ScheduledNotification(
                id, TYPE, schedule.scheduleId(), schedule.userId(), schedule.title(),
                scheduledAt, trigger);
    }

    private record Occurrence(OffsetDateTime scheduledAt, NotificationTrigger trigger) {
    }
}

package com.kbieum.backend.schedule.notify;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class ScheduleNotificationPolicyTest {

    private final ScheduleNotificationPolicy policy =
            new ScheduleNotificationPolicy(LocalTime.of(9, 0), 1, 60);

    @Test
    void 금융일정은_하루전과_당일_아홉시에_알린다() {
        NotificationSchedule schedule = schedule("sc_fin", "카드값", null);

        assertThat(policy.plan(schedule))
                .extracting(ScheduledNotification::scheduledAt)
                .containsExactly(
                        OffsetDateTime.parse("2099-09-14T09:00:00+09:00"),
                        OffsetDateTime.parse("2099-09-15T09:00:00+09:00"));
        assertThat(policy.plan(schedule))
                .extracting(ScheduledNotification::trigger)
                .containsExactly(NotificationTrigger.DAY_BEFORE, NotificationTrigger.SAME_DAY);
    }

    @Test
    void 시각없는_개인일정은_당일_아홉시에만_알린다() {
        assertThat(policy.plan(schedule("sc_personal", "병원", null)))
                .singleElement()
                .satisfies(notification -> {
                    assertThat(notification.scheduledAt())
                            .isEqualTo(OffsetDateTime.parse("2099-09-15T09:00:00+09:00"));
                    assertThat(notification.trigger()).isEqualTo(NotificationTrigger.SAME_DAY);
                    assertThat(notification.type()).isEqualTo("schedule_reminder");
                });
    }

    @Test
    void 시각있는_개인일정은_당일아홉시와_한시간전에_알린다() {
        assertThat(policy.plan(schedule("sc_timed", "병원", LocalTime.of(15, 30))))
                .extracting(ScheduledNotification::scheduledAt)
                .containsExactly(
                        OffsetDateTime.parse("2099-09-15T09:00:00+09:00"),
                        OffsetDateTime.parse("2099-09-15T14:30:00+09:00"));
    }

    @Test
    void 두_알림시각이_같으면_한번만_계획한다() {
        assertThat(policy.plan(schedule("sc_same_time", "병원", LocalTime.of(10, 0))))
                .singleElement()
                .extracting(ScheduledNotification::scheduledAt)
                .isEqualTo(OffsetDateTime.parse("2099-09-15T09:00:00+09:00"));
    }

    @Test
    void 알림아이디는_일정과_예정시각이_같으면_항상_같다() {
        NotificationSchedule schedule = schedule("sc_id", "병원", LocalTime.of(15, 30));

        assertThat(policy.plan(schedule).getLast().notificationId())
                .isEqualTo(policy.plan(schedule).getLast().notificationId());
    }

    private static NotificationSchedule schedule(String id, String category, LocalTime time) {
        return new NotificationSchedule(
                id, "user_1", "일정 제목", category, LocalDate.of(2099, 9, 15), time);
    }
}

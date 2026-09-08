package com.kbieum.backend.schedule.notify;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ScheduleNotificationProcessorTest {

    @Mock
    private ScheduleNotificationRepository repository;
    @Mock
    private ScheduleNotificationSender sender;

    private ScheduleNotificationProcessor processor;

    @BeforeEach
    void setUp() {
        ScheduleNotificationPolicy policy =
                new ScheduleNotificationPolicy(LocalTime.of(9, 0), 1, 60);
        processor = new ScheduleNotificationProcessor(repository, policy);
    }

    @Test
    void 현재분에_도래한_미발송알림만_보내고_이력을남긴다() {
        OffsetDateTime now = OffsetDateTime.parse("2099-09-14T09:00:24+09:00");
        NotificationSchedule financial = new NotificationSchedule(
                "sc_fin", "user_1", "카드값 결제일", "카드값",
                LocalDate.of(2099, 9, 15), null);
        when(repository.findSchedulesBetween(
                LocalDate.of(2099, 9, 14), LocalDate.of(2099, 9, 15)))
                .thenReturn(List.of(financial));
        when(repository.wasSent(any())).thenReturn(false);
        when(repository.recordSent(any(), any())).thenReturn(true);

        assertThat(processor.processDue(now, sender)).isEqualTo(1);

        verify(sender).send(any());
        verify(repository).recordSent(
                any(), org.mockito.ArgumentMatchers.eq(
                        OffsetDateTime.parse("2099-09-14T09:00:00+09:00")));
    }

    @Test
    void 이미_발송한_알림은_다시보내지않는다() {
        OffsetDateTime now = OffsetDateTime.parse("2099-09-14T09:00:00+09:00");
        NotificationSchedule financial = new NotificationSchedule(
                "sc_fin", "user_1", "카드값 결제일", "카드값",
                LocalDate.of(2099, 9, 15), null);
        when(repository.findSchedulesBetween(any(), any())).thenReturn(List.of(financial));
        when(repository.wasSent(any())).thenReturn(true);

        assertThat(processor.processDue(now, sender)).isZero();

        verify(sender, never()).send(any());
        verify(repository, never()).recordSent(any(), any());
    }

    @Test
    void 전송이_실패하면_발송이력을_남기지않는다() {
        OffsetDateTime now = OffsetDateTime.parse("2099-09-14T09:00:00+09:00");
        NotificationSchedule financial = new NotificationSchedule(
                "sc_fin", "user_1", "카드값 결제일", "카드값",
                LocalDate.of(2099, 9, 15), null);
        when(repository.findSchedulesBetween(any(), any())).thenReturn(List.of(financial));
        when(repository.wasSent(any())).thenReturn(false);
        doThrow(new IllegalStateException("FCM failure")).when(sender).send(any());

        assertThatThrownBy(() -> processor.processDue(now, sender))
                .isInstanceOf(IllegalStateException.class);
        verify(repository, never()).recordSent(any(), any());
    }
}

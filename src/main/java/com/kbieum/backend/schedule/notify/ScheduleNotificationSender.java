package com.kbieum.backend.schedule.notify;

/**
 * 실제 알림 전송 경계. C의 기기 토큰 조회 경로와 FCM 어댑터가 준비되면 구현체를 연결한다.
 */
@FunctionalInterface
public interface ScheduleNotificationSender {

    void send(ScheduledNotification notification);
}

package com.kbieum.backend.contract.port;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * {@code schedule} 모듈이 구현한다. VISIT-03이 <b>같은 날 장소가 있는 일정</b>을 읽을 때 쓴다.
 *
 * <p>{@code visit}과 {@code schedule}이 같은 레인(B)이지만 모듈이 달라 포트를 둔다(R5).
 */
public interface SchedulePort {

    /** {@code LIFE_SCHEDULE} 중 {@code address_id}가 있는 것만. */
    List<ScheduleView> findWithAddressOn(String userId, LocalDate date);

    /**
     * {@code from} 이후(당일 포함) 사용자의 생활 일정 전부 — {@code address_id} 유무와 무관하다.
     * LLM 턴 파싱이 "그 병원 예약 3시로 해줘" 같은 발화에서 어떤 {@code schedule_id}를
     * 가리키는지 판단할 근거로 턴 컨텍스트에 실어 보낼 때 쓴다.
     */
    List<UpcomingScheduleView> findUpcoming(String userId, LocalDate from);

    /**
     * @param time <b>nullable</b> — ★ 시각은 없을 수 있다. 없으면 VISIT-03이
     *        "그 지점의 해당일 마지막 가용 슬롯"으로 추정하고 {@code time_estimated: true}를
     *        실어 보낸다. {@code LIFE_SCHEDULE.event_date} + {@code event_time}에 대응한다.
     */
    record ScheduleView(String scheduleId, String title, LocalDate date,
                        LocalTime time, double lat, double lng) {
    }

    /** @param time <b>nullable</b> — 등록 시점에 시각이 없을 수 있다(schedule.life package-info 참고). */
    record UpcomingScheduleView(String scheduleId, String title, LocalDate date, LocalTime time) {
    }
}

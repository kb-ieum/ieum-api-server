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
     * @param time <b>nullable</b> — ★ 시각은 없을 수 있다. 없으면 VISIT-03이
     *        "그 지점의 해당일 마지막 가용 슬롯"으로 추정하고 {@code time_estimated: true}를
     *        실어 보낸다. {@code LIFE_SCHEDULE.event_date} + {@code event_time}에 대응한다.
     */
    record ScheduleView(String scheduleId, String title, LocalDate date,
                        LocalTime time, double lat, double lng) {
    }
}

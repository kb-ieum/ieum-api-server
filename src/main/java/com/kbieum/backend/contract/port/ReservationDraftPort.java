package com.kbieum.backend.contract.port;

import com.kbieum.backend.contract.value.ProgressId;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * {@code visit} 모듈(레인 B)이 구현한다. <b>세션 인메모리 예약 초안</b>에 대한 접근.
 *
 * <p>★ 초안은 {@code RESERVATION} row가 아니다. 슬롯 차감도 없다.
 * 예약이 만들어지고 슬롯이 줄어드는 곳은 {@code POST /reservations} 한 곳뿐이다.
 */
public interface ReservationDraftPort {

    void create(String sessionId, String taskInstanceId, ProgressId stepProgressId);

    Optional<DraftView> get(String sessionId);

    void clear(String sessionId);

    /**
     * 집 좌표에서 가장 가까운 지점의 가장 빠른 연속 슬롯으로 초안을 자동 생성한다({@code source
     * = auto_nearest}). FIN-07처럼 {@code feasible='N'}이라 클라이언트 왕복 없이 서버가 곧바로
     * VISIT-02 초안을 만들어야 하는 진입 action이 쓴다(kb-algorithm-study/ieum-api-server#102).
     *
     * @return 예약 가능한 지점을 하나도 못 찾으면 empty.
     */
    Optional<DraftView> createFromHome(String sessionId, String taskInstanceId,
            ProgressId stepProgressId, double homeLat, double homeLng);

    /**
     * @param source {@code auto_nearest} | {@code visit03_optimized} | {@code user_selected}.
     *        ★ {@code user_selected} 초안은 VISIT-03이 다시 돌아도 <b>덮어쓰지 않는다.</b>
     * @param optimizationReason {@code source == visit03_optimized}일 때만. 그 외 null —
     *        최적화 제안이 없으면 이유를 억지로 만들지 않는다.
     * @param timeEstimated "해당일 마지막 가용 슬롯"으로 추정했는지. true면 화면에
     *        추정 시각 안내가 붙는다 — 추정치임을 숨기지 않는다.
     */
    record DraftView(String orgId, String slotId, OffsetDateTime visitDatetime,
                     String source, String optimizationReason, boolean timeEstimated) {
    }
}

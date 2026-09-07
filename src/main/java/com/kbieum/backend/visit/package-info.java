/**
 * <b>visit — 방문 최적화 시스템 (레인 B)</b>
 *
 * <p>"언제, 어디서 가는 게 최선인가?" — VISIT-02 초안 자동 생성 → VISIT-03 최적화 →
 * VISIT-04 확정.
 *
 * <p>★ <b>슬롯 카운터가 움직이는 지점은 두 곳뿐이다</b>: 확정({@code −1})과 취소({@code +1}).
 * 초안 생성·갱신에서는 차감이 없다. 그래서 동시성 처리도 확정 지점 한 곳만 보면 된다.
 *
 * <p>★ <b>어떤 경우에도 이 모듈이 스스로 예약을 만들거나 바꾸지 않는다.</b>
 * 사용자가 신청해야 예약이 생긴다.
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code PLACE} · {@code ORGANIZATION} · {@code ORG_WEEKLY_SCHEDULE} ·
 * {@code ORG_SLOT} · {@code RESERVATION} · {@code RESERVATION_SLOT}<br>
 * Flyway 대역: <b>V2xx</b>

 * <h2>의존 규칙 (R1~R5)</h2>
 * <ul>
 *   <li><b>R1</b> — 모든 모듈은 {@code contract}에만 의존한다. <b>모듈 간 수평 의존 금지.</b></li>
 *   <li><b>R2</b> — {@code contract}는 어떤 모듈에도 의존하지 않고 로직을 갖지 않는다
 *       (인터페이스·record·enum만).</li>
 *   <li><b>R3</b> — 예외는 {@code conversation → nlu} 하나뿐이다. 파싱 결과가 오케스트레이션의
 *       직접 입력이라 포트로 감싸도 얻는 게 없다.</li>
 *   <li><b>R4</b> — <b>다른 모듈의 엔티티를 JPA 연관관계로 걸지 않는다.</b>
 *       {@code @ManyToOne User user}가 아니라 {@code String userId}.
 *       (DB에는 FK 제약을 걸어도 된다 — 끊는 것은 자바 코드의 의존이지 데이터 모델이 아니다.)</li>
 *   <li><b>R5</b> — 다른 모듈의 테이블을 직접 조회하지 않는다. 필요하면 {@code contract}에
 *       조회 포트를 추가한다.</li>
 * </ul>
 */
package com.kbieum.backend.visit;

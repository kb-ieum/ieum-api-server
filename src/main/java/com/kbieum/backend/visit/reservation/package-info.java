/**
 * <b>visit.reservation — 예약 생애주기 (레인 B)</b>
 *
 * <p>VISIT-02(초안 자동 생성, 거주지 기준) · VISIT-03(최적화 ①~④) ·
 * VISIT-04(확정 — <b>슬롯이 움직이는 유일한 지점</b>) · FIN-13(취소).
 *
 * <p>★ <b>초안은 세션 인메모리다.</b> {@code RESERVATION}에 "초안" 상태를 두면 슬롯 카운터
 * 의미가 흐려지고 정리 배치가 필요해진다.
 *
 * <p>★ <b>{@code source: "user_selected"}인 초안은 VISIT-03이 다시 돌아도 덮어쓰지 않는다.</b>
 *
 * <p>★ <b>슬롯 가용성은 항상 "필요 칸 수(N)만큼 연속"이 기준이다.</b> 이 판단을 <b>한 곳에서만</b>
 * 구현하고 세 지점(초안 생성 · 최적화 후보 탐색 · 초안 슬롯 변경)이 전부 그것을 호출한다.
 * 확정 시점에는 같은 조건을 <b>트랜잭션 안에서 다시 검증</b>하고, 영향받은 행 수가 N과 다르면
 * 롤백 + {@code 409 SLOT_UNAVAILABLE}.
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code RESERVATION} · {@code RESERVATION_SLOT}<br>
 * 상수: {@code app.visit.*}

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
package com.kbieum.backend.visit.reservation;

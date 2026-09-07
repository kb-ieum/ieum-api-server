/**
 * <b>visit.organization — 지점·장소·예약 슬롯 (레인 B)</b>
 *
 * <p>{@code PLACE} / {@code ORGANIZATION} / {@code ORG_WEEKLY_SCHEDULE} / {@code ORG_SLOT}.
 *
 * <p>★ <b>{@code ORG_SLOT}을 수기로 넣지 않는다.</b> {@code ORG_WEEKLY_SCHEDULE} 템플릿에서
 * 향후 4주치를 생성하는 배치가 만든다(앱 기동 시 + 매일 새벽). 시드는 템플릿까지만 책임진다.
 *
 * <p>⚠️ <b>데모 당일 날짜가 슬롯 생성 범위 안에 있어야 한다.</b>
 *
 * <p>★ 슬롯은 영업시간(월~금 09:00~16:00)·점심(12:00~13:00) 제외 구간에만 생성되므로,
 * <b>연속성 검사 하나로 점심시간·영업종료를 걸치는 조합이 자동으로 빠진다.</b>
 *
 * <p>★ 데모 시나리오 5가 성립하려면 <b>"집 근처"와 "병원 근처"가 다른 지점</b>이어야 한다 —
 * 지점 최소 3곳(A: 거주지 최근접 / B: 병원 반경 1.5km 내 / C: 대조군).
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code PLACE} · {@code ORGANIZATION} · {@code ORG_WEEKLY_SCHEDULE} · {@code ORG_SLOT}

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
package com.kbieum.backend.visit.organization;

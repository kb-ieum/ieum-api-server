/**
 * <b>finance.reissue — 통장 재발급 FIN-07 (레인 C)</b>
 *
 * <p>{@code FIN_07_REISSUE_APPLY}는 {@code feasible='N'}·완전대면 고정이라 클라이언트에
 * 내려보내지 않는다(docs/backend/10-channel-visit-rules.md 1-7절). 진입 action이 디스패치되면
 * 이 패키지의 핸들러가 곧바로 사용자 집 좌표 기준 가장 가까운 지점의 예약 초안을 만들어
 * {@code RESERVATION_DRAFT_READY}로 응답한다 — 필드도 게이트도 없다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: 없음(초안은 {@code visit} 소유 인메모리 상태)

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
package com.kbieum.backend.finance.reissue;

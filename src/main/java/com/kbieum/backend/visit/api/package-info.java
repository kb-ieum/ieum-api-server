/**
 * <b>visit.api — 지점·예약 엔드포인트 (레인 B)</b>
 *
 * <p>{@code GET /branches} · {@code GET /branches/{org_id}/slots} ·
 * {@code GET|PATCH /reservations/draft} · {@code POST /reservations} ·
 * {@code GET /reservations} · {@code DELETE /reservations/{id}}.
 * {@code PLACE_SEARCH} action의 {@code ActionHandler} 구현도 여기.
 *
 * <p>★ <b>거리 기준점이 두 개인 것은 의도된 것이다</b>: {@code GET /branches}는 <b>기기 현재
 * 위치</b>(권한 없으면 거주지 + {@code distance_origin: "home"}), VISIT-02 초안 자동 생성은
 * 사용자가 화면을 보고 있지 않은 백그라운드 계산이라 <b>거주지</b>.
 *
 * <p>★ <b>예약 불가 지점도 목록에서 숨기지 않는다</b> — "가까운 곳이 있는데 왜 안 보이지"를
 * 막고 대신 불가임을 명시한다.
 *
 * <p>소유 레인: <b>B</b> / 소유 테이블: 없음 (위 패키지들의 것을 쓴다)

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
package com.kbieum.backend.visit.api;

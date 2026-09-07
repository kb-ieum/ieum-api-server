/**
 * <b>contract.value — 값 객체</b>
 *
 * <p>담긴 것: {@code Money}(항상 정수 원) · {@code ProgressId}(멱등성 키) ·
 * {@code ActionProgressId}(와이어에 나가는 유일한 진행 식별자) · {@code StateId}
 *
 * <p>★ <b>금액은 항상 {@code long} 원 단위</b>이고 표시 문자열은 별도({@code *_display})다.
 * 문자열·소수로 다루면 TTS가 말하는 값과 화면 값이 갈라진다.
 *
 * <p>소유 레인: 공동 (동결)<br>
 * 소유 테이블: 없음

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
package com.kbieum.backend.contract.value;

/**
 * <b>contract.envelope — 대화 응답</b>
 *
 * <p>{@code ieum-spec/shared/03-api-contract.md} 4절과 1:1. 대화 턴 · action 완료 결과 · 예약 확정/취소 ·
 * 자동이체 해지가 전부 이 형태로 나간다.
 *
 * <p>담긴 것: {@code Envelope} · {@code NextDirective} · {@code FieldView} ·
 * {@code DisplayItem} · {@code TurnContext}
 *
 * <p>★ <b>화면 ID는 어디에도 나오지 않는다.</b> 서버는 무엇을 해야 하는지를 말하고,
 * 그것을 어느 화면으로 여느냐는 앱이 정한다 — 계약에 {@code ScreenId}를 두면 R2가 깨진다.
 *
 * <p>★ <b>표시값은 {@code List<DisplayItem>}이다.</b> Map으로 내보내면 순서가 사라지는데
 * <b>순서가 계약이다.</b>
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
package com.kbieum.backend.contract.envelope;

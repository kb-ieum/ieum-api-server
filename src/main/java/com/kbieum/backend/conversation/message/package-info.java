/**
 * <b>conversation.message — 대화 이력 (레인 A)</b>
 *
 * <p>{@code CONVERSATION_SESSION} / {@code CONVERSATION_MESSAGE} 영속.
 *
 * <p>★ <b>이 테이블은 실제 발화·응답만 담는다.</b> PIN 입력 결과 같은 action 제출은 새 메시지
 * row로 만들지 않는다 — 발화가 아니고, {@code ACTION_PROGRESS}가 이미 그 기록을 담당한다.
 * 대신 신호를 보낸 그 assistant 메시지에 {@code next_interface}/{@code interface_outcome}로
 * 사후 기록한다.
 *
 * <p>★ 도움 요청({@code POST /actions/{id}/help})은 <b>assistant row만</b> 남기고
 * {@code turn_seq}는 직전 턴과 같다 — 사용자가 하지 않은 말을 이력에 적지 않는다.
 *
 * <p>소유 레인: <b>A</b><br>
 * 소유 테이블: {@code CONVERSATION_SESSION} · {@code CONVERSATION_MESSAGE}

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
package com.kbieum.backend.conversation.message;

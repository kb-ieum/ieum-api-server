/**
 * <b>conversation.session — 인메모리 세션·업무 대기열 (레인 A)</b>
 *
 * <p>{@code ConcurrentHashMap<sessionId, Session>} + 유휴 TTL 30분
 * ({@code app.session.ttl}).
 *
 * <p>담는 것: 업무 대기열(pending 큐) · 마지막 시스템 질문 · 예약 초안 ·
 * 실시간 신호 카운트({@code retry}/{@code confusion}/{@code help}).
 *
 * <p>★ <b>영속화 경계</b>: 큐 항목이 {@code in_progress}로 전환되는 순간(= 사용자가 "네"라고
 * 한 순간)부터만 DB에 남긴다. 지나가듯 언급만 한 업무는 흔적을 남기지 않는다.
 *
 * <p>⚠️ 세션이 인메모리라 <b>앱 인스턴스는 1개로 고정한다.</b> 스케일아웃하려면 Redis로 빼야 한다.
 *
 * <p>소유 레인: <b>A</b> / 소유 테이블: 없음 (인메모리)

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
package com.kbieum.backend.conversation.session;

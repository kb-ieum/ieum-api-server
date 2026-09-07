/**
 * <b>conversation — 대화 오케스트레이션 (레인 A)</b>
 *
 * <p>세션 · 업무 대기열 · 턴 진행. <b>모든 업무가 여기를 거친다</b>는 것이 이 모듈의
 * 설계 제약이다 — 소박하게 짜면 누가 어떤 기능을 붙이든 이 파일을 열어야 한다.
 * 그래서 허브는 {@code ActionHandler} 인터페이스만 알고, 구현체가 자기를 등록한다.
 *
 * <p>소유 레인: <b>A</b><br>
 * 소유 테이블: {@code CONVERSATION_SESSION} · {@code CONVERSATION_MESSAGE}<br>
 * Flyway 대역: <b>V1xx</b><br>
 * 외부 의존: OpenAI(Spring AI) · Typecast(TTS)
 *
 * <p>근거 문서: {@code docs/backend/04-conversation-pipeline.md}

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
package com.kbieum.backend.conversation;

/**
 * <b>nlu.llm — LLM 턴 파싱 (레인 A)</b>
 *
 * <p>프롬프트 조립 → Spring AI 호출 → 구조화 출력 역직렬화.
 *
 * <p>★ <b>구조화 출력(structured outputs)으로 스키마를 강제한다.</b> 프롬프트로 "JSON으로
 * 답하라"고 부탁하지 않는다 — 강제하면 "응답이 스키마를 벗어남" 실패가 원천적으로 사라진다.
 * {@code action_id}는 카탈로그에서 만든 <b>enum으로 제한</b>한다.
 *
 * <p>⚠️ <b>네이티브 tool-calling 루프는 쓰지 않는다</b> — 왕복이 LLM 2회가 되어 "턴당 1회"가
 * 깨진다. 우리가 필요한 것은 실행이 아니라 <b>선택</b>이다.
 *
 * <p>★ 재시도는 Spring AI의 retry 설정으로 한다({@code app.llm.max-retries}). 코드에 루프를
 * 넣지 않는다. 실패하면 <b>잡담 분기로 폴백</b>한다 — 잘못 추측해 엉뚱한 업무를 시작하는
 * 것보다 안전하다.
 *
 * <p>소유 레인: <b>A</b> / 소유 테이블: 없음 (판단 로그는 애플리케이션 로그만)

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
package com.kbieum.backend.nlu.llm;

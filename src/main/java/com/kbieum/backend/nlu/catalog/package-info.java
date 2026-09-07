/**
 * <b>nlu.catalog — LLM action 카탈로그 (레인 A)</b>
 *
 * <p>★ <b>카탈로그는 {@code ACTION_MASTER}에서 생성한다 — 사람이 손으로 쓰지 않는다.</b>
 * <pre>{@code
 * SELECT a.action_id, t.domain, a.label, a.field_schema
 * FROM   ACTION_MASTER a
 * JOIN   TASK_STEP     s ON s.action_id = a.action_id
 * JOIN   TASK_TYPE     t ON t.task_type_id = s.task_type_id
 * WHERE  a.family = 'TASK_STEP' AND s.step_order = 1
 * ORDER  BY t.domain, a.action_id;
 * }</pre>
 *
 * <p>★ <b>{@code step_order = 1}인 단계의 action만</b> 들어간다(업무당 1행). 다단계 업무도
 * 한 번만. {@code feasible='N'}인 진입 action(FIN-08~10)은 <b>들어간다</b> —
 * LLM이 "상품 상담 받고 싶어"를 분류해야 하기 때문이다.
 *
 * <p>★ 도메인 태그 {@code [FIN]}/{@code [LIFE]}를 붙인다 — LLM이 "예약"(상담 예약)과
 * "일정"(생활 일정)을 가르는 근거이고, CHN 진입 조건이 같은 값을 본다.
 *
 * <p>⚠️ <b>상태로 카탈로그를 필터링하지 않는다.</b> 프롬프트 캐시가 무효화되고, 출금동의가
 * 없다고 송금을 빼면 "이 계좌는 보내기가 아직 안 되어 있어요"로 갈 대화 갈래가 사라진다.
 *
 * <p>소유 레인: <b>A</b> (시드 {@code ACTION_MASTER}도 A 소유. B는 읽기만)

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
package com.kbieum.backend.nlu.catalog;

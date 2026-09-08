/**
 * <b>channel — 금융접근실패탐지시스템 FAFDS (레인 B)</b>
 *
 * <p>"이 업무, 어디까지 비대면으로 끝낼 수 있나?"(CHN-01) +
 * "이 사람이 지금 혼자 해낼 수 있나?"(CHN-02) + 진행 추적(CHN-03).
 *
 * <p>★ <b>전부 룰이다 — LLM을 쓰지 않는다.</b> 같은 입력에 같은 결과가 나와야 한다.
 * {@code channel.rule}은 <b>외부 의존 없는 순수 계산 로직</b>으로 유지해 단위 테스트로 못박는다.
 *
 * <p>★ <b>CHN 계층 전체가 {@code TASK_TYPE.domain = 'FIN'}에서만 돈다.</b>
 * 생활 일정 등록이 어렵다고 지점에 갈 일은 없다.
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code TASK_TYPE} · {@code TASK_STEP} · {@code TASK_STEP_GATE} ·
 * {@code ACTION_MASTER} · {@code TASK_INSTANCE} · {@code TASK_STEP_PROGRESS} ·
 * {@code ACTION_PROGRESS} · {@code PERSONALIZATION_PROFILE} · {@code TASK_TYPE_SUCCESS_RATE}<br>
 * Flyway 대역: <b>V2xx</b>
 *
 * <p>근거 문서: {@code docs/backend/10-channel-visit-rules.md} · {@code docs/backend/07-channel-visit-schedule.md}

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
package com.kbieum.backend.channel;

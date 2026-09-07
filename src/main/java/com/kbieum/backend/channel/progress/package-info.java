/**
 * <b>channel.progress — CHN-03 진행 추적 (레인 B)</b>
 *
 * <p>{@code TaskProgressPort} 구현. {@code TASK_INSTANCE} / {@code TASK_STEP_PROGRESS} /
 * {@code ACTION_PROGRESS}를 소유한다.
 *
 * <p>★ <b>인스턴스 생성 시 전 단계를 미리 {@code pending}으로 만든다.</b> 도달할 때 만들면
 * {@code GET /reservations}의 {@code pending_visits}를 조회할 수 없다(row 자체가 없으므로).
 * 단계가 최대 2개라 비용도 없다.
 *
 * <p>★ 핵심 세 가지: (1) <b>인증 실패는 단계 상태를 바꾸지 않는다</b>({@code pending} 유지,
 * 재시도 무제한) (2) <b>{@code abandoned}와 {@code failed}를 반드시 구분한다</b>(성공률 분모에서
 * {@code abandoned} 제외) (3) <b>대면 단계는 예약이 확정되는 시점에 {@code completed}</b>
 * (실제 방문 여부는 추적하지 않는다).
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code TASK_INSTANCE} · {@code TASK_STEP_PROGRESS} · {@code ACTION_PROGRESS}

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
package com.kbieum.backend.channel.progress;

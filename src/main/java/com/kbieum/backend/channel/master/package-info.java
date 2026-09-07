/**
 * <b>channel.master — 업무 마스터 데이터 (레인 B)</b>
 *
 * <p>{@code TASK_TYPE}(업무유형 16종) / {@code TASK_STEP} / {@code TASK_STEP_GATE} /
 * {@code ACTION_MASTER}(게이트 6 + 업무 단계 17)의 시드와 조회.
 *
 * <p>⚠️ <b>{@code FR-S-FIN-07}만 2단계다.</b> 이 하나가 다단계 프로토콜 전체를 검증하는
 * 유일한 케이스이므로 <b>시드가 틀리면 통합 지점 ②가 통째로 막힌다.</b>
 *
 * <p>⚠️ <b>{@code ACTION_MASTER} 시드는 레인 A 소유다</b>(LLM 카탈로그와 같은 출처).
 * B는 {@code action_id}로 <b>읽기만</b> 한다.
 *
 * <p>⚠️ <b>시드에 절대 날짜를 박지 않는다</b> — 데모 당일에 과거가 된다. 전부 기동 시점
 * 기준 상대 날짜로.
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code TASK_TYPE} · {@code TASK_STEP} · {@code TASK_STEP_GATE} ·
 * {@code ACTION_MASTER} · {@code PERSONALIZATION_PROFILE} · {@code TASK_TYPE_SUCCESS_RATE}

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
package com.kbieum.backend.channel.master;

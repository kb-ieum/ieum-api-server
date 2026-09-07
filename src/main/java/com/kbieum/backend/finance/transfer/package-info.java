/**
 * <b>finance.transfer — 송금·납부·자동이체 FIN-04~06 (레인 C)</b>
 *
 * <p>검증 5단계(① 출금이체 동의 ② 수취인 확정 ③ 잔액 ④ 한도 ⑤ 확인 화면 → PIN)를
 * <b>PIN 요구 전에 전부 통과</b>시킨다. 그러면 PIN 이후에 남는 실패는 외부 API 호출 하나뿐이다.
 *
 * <p>★ <b>멱등성</b>: {@code TASK_STEP_PROGRESS.progress_id}를 그대로 키로 쓰고
 * {@code TRANSACTION.idempotency_key}에 UNIQUE 제약을 건다.
 * <b>거래 row를 시도 전에 먼저 만든다</b>({@code status=pending}) — 성공 후에 만들면
 * "시도했는데 결과를 모르는" 상태를 기록할 곳이 없다.
 *
 * <p>★★ <b>{@code unknown}은 성공도 실패도 아니다 — 가장 위험한 구간.</b>
 * ❌ 자동 재시도(이중 송금) ❌ 성공 간주 ❌ "다시 해보시겠어요?"라고 묻기.
 * 상태를 {@code unknown}으로 두고 <b>조회로 확정</b>하고(5초 후 1회), 확정되면 FCM으로 알린다.
 *
 * <p>★ <b>자동이체는 즉시 이체가 아니다</b> — 결과물은 {@code AUTOTRANSFER_RULE} row 등록이다.
 * ①만 적용하고 ③잔액·④한도는 확인하지 않는다(미래에 실행될 규칙이라 지금 잔액은 의미가 없다).
 * 다만 <b>{@code SELF_AUTH}는 그대로 요구한다</b> — 지속되는 출금 권한을 만드는 행위다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: {@code TRANSACTION} · {@code AUTOTRANSFER_RULE}<br>
 * 상수: {@code app.transfer.*}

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
package com.kbieum.backend.finance.transfer;

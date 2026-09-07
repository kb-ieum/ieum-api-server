/**
 * <b>finance — 조회와 거래 실행 (레인 C)</b>
 *
 * <p>★ <b>원칙: 되돌릴 수 없는 것을 마지막에 둔다.</b>
 * 검증(동의·수취인·잔액·한도) → 확인 화면 → PIN → 실행.
 * 순서를 뒤집으면 시니어에게 PIN을 받아놓고 "잔액이 부족해요"라고 말하게 된다.
 *
 * <p>★ <b>잔액 부족·한도 초과·출금동의 없음은 HTTP 에러가 아니라 대화 응답이다.</b>
 *
 * <p>소유 레인: <b>C</b><br>
 * 소유 테이블: {@code ACCOUNT} · {@code ACCOUNT_CONSENT} · {@code TRANSACTION} ·
 * {@code CARD} · {@code CARD_TRANSACTION} · {@code INSURANCE_POLICY} ·
 * {@code FAVORITE_RECIPIENT} · {@code AUTOTRANSFER_RULE} · {@code ADDRESS}<br>
 * Flyway 대역: <b>V3xx</b> / 외부 의존: 오픈뱅킹은 <b>어댑터 인터페이스만</b>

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
package com.kbieum.backend.finance;

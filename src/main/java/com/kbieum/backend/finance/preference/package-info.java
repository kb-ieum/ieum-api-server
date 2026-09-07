/**
 * <b>finance.preference — 즐겨찾기·대표계좌 FIN-11/12 (레인 C)</b>
 *
 * <p>{@code FAVORITE_RECIPIENT} / {@code ACCOUNT.is_representative}.
 * 상태만 바뀌고 금전 영향이 없어 게이트가 없다.
 *
 * <p>★ <b>{@code POST /favorites}는 계좌실명조회로 예금주명을 확인한 뒤 저장한다.</b>
 * 이후 송금에서 이 별칭이 <b>재확인 없이</b> 쓰이므로 등록 시점에 확인해야 한다.
 * 별칭 중복은 {@code 409 FAVORITE_ALIAS_DUPLICATE}.
 *
 * <p>★ 게이트가 없어도 {@code POST /actions/{id}/complete}는 거친다 —
 * <b>실행 전 확인 원칙이 모든 업무에서 발동한다.</b>
 *
 * <p>★ <b>"딸" 즐겨찾기 시드가 데모 시나리오 3의 전제다.</b> 시드에 없으면 송금 시연이 막힌다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: {@code FAVORITE_RECIPIENT}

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
package com.kbieum.backend.finance.preference;

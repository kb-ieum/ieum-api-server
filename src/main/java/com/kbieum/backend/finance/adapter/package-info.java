/**
 * <b>finance.adapter — 오픈뱅킹 어댑터 (레인 C)</b>
 *
 * <p>{@code TransferPort} 인터페이스 + 구현체 둘.
 *
 * <p>★ <b>{@code OpenBankingTransferAdapter}는 인터페이스와 호출 형태만 정의하고 구현하지
 * 않는다.</b> 이용기관 등록이 전제라 해커톤 기간에 붙일 수 없다.
 * "실 서비스로 가려면 이 어댑터만 채우면 된다"를 보여주는 것이 실현가능성 설명에 더 유효하다 —
 * <b>제약이지 결함이 아니므로 발표에서 숨기지 않는 편이 낫다.</b>
 *
 * <p>★ <b>{@code MockTransferAdapter}는 실패도 흉내낼 수 있어야 한다</b>:
 * 잔액 부족 · 한도 초과 · <b>타임아웃</b>({@code unknown} 흐름 시연) · 수취 계좌 오류.
 * <b>성공 응답만 돌려주는 목은 쓸모가 절반이다</b> — 데모 중 예외가 났을 때 아무도 대응
 * 방법을 모른다.
 *
 * <p>소유 레인: <b>C</b> / 설정: {@code app.finance.mock.*}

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
package com.kbieum.backend.finance.adapter;

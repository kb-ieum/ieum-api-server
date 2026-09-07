/**
 * <b>finance.account — 계좌·카드·보험 (레인 C)</b>
 *
 * <p>{@code ACCOUNT} / {@code ACCOUNT_CONSENT} / {@code CARD} / {@code CARD_TRANSACTION} /
 * {@code INSURANCE_POLICY}.
 *
 * <p>★ <b>오픈뱅킹 단일 체계다</b>(마이데이터가 아니다). 계좌 등록(=조회 권한)과 출금이체
 * 동의가 {@code consent_type}으로 나뉘어 <b>"계좌 등록만 하고 출금동의는 안 한 상태"가
 * 표현 가능하다</b> — 그게 "이 계좌는 보내기가 아직 안 되어 있어요"의 판단 근거다.
 *
 * <p>★ <b>"이번 달 카드 이용금액"은 컬럼으로 두지 않는다</b> — {@code CARD_TRANSACTION}
 * 집계로 파생시킨다. 저장하면 갱신 주체와 시점이 또 문제가 된다.
 *
 * <p>⚠️ 카드·보험은 <b>오픈뱅킹 범위 밖</b>이다. 실 서비스는 카드사·보험사 별도 연동이
 * 전제고, 해커톤은 목데이터다.
 *
 * <p>소유 레인: <b>C</b>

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
package com.kbieum.backend.finance.account;

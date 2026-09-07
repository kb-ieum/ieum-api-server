/**
 * <b>finance.inquiry — 조회형 업무 FIN-01~03 (레인 C)</b>
 *
 * <p>상태를 바꾸지 않으므로 거래 실행과 무관하다.
 *
 * <p>★ <b>진입 전에 민감정보 게이트({@code AuthGatePort})를 확인한다.</b> 5분 초과면
 * 리소스 경로는 {@code 401 REAUTH_REQUIRED}, 대화 경로는
 * {@code next{kind:"state", id:"REAUTH_REQUIRED"}} 선제 신호.
 *
 * <p>★ <b>결과가 비면 막다른 화면을 만들지 않는다</b> — {@code empty_action.action}에
 * {@code LINK_ACCOUNT}로 가는 다음 행동을 담는다.
 *
 * <p>소유 레인: <b>C</b> / 담당 action: {@code FIN_01~03_INQUIRY_*}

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
package com.kbieum.backend.finance.inquiry;

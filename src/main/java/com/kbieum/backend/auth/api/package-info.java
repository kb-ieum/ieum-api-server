/**
 * <b>auth.api — 인증 엔드포인트 (레인 C)</b>
 *
 * <p>가입 · 로그인(PIN/생체/SMS) · 토큰 갱신 · 로그아웃 · {@code POST /auth/step-up}.
 * {@code SELF_AUTH}·{@code PHONE_VERIFY}의 {@code ActionHandler} 구현도 여기 둔다 —
 * <b>엔드포인트는 검증 주체가 소유하고</b> 대화 응답 생성만 {@code TurnResumePort}로 A에 위임한다.
 *
 * <p>★ 이 두 action은 {@code failure_mode = 'sync_4xx'}다 — 실패 시
 * {@code ApiException(AUTH_FAILED)}를 던져 <b>동기 401</b>로 즉답하고, 성공하면 202 + 폴링.
 *
 * <p>★ {@code POST /auth/step-up}을 {@code SELF_AUTH}와 분리한 이유: <b>송금 실행이
 * {@code SELF_AUTH} 안에서 일어나므로</b>, 한 경로에 두면 "PIN만 확인하려던 요청이 돈을
 * 움직일 수 있는" 계약이 된다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: 없음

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
package com.kbieum.backend.auth.api;

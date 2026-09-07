/**
 * <b>auth.gate — 민감정보 접근 게이트 (레인 C)</b>
 *
 * <p>{@code AuthGatePort} 구현. {@code DEVICE.last_sensitive_auth_at}이 5분
 * ({@code app.gate.sensitive-auth-sec}) 이내인지 본다.
 *
 * <p>★ <b>두 경로의 처리가 다르다</b>: 리소스 경로는 {@code 401 REAUTH_REQUIRED} → 클라이언트가
 * 인터셉터에서 처리하고 <b>원 요청을 재시도</b>. 대화 경로는 조회를 <b>실행하지 않고</b>
 * 선제 신호를 내려보내고, 인증 성공 후 서버가 진행중 업무를 들고 있다가 이어서 처리한다 —
 * <b>사용자가 원래 발화를 재전송하지 않아도 된다.</b>
 *
 * <p>★ 이것을 Security 필터로 올리지 않는 이유: 필터가 "어느 API가 민감정보인가"를 알아야 해서
 * 오히려 복잡해진다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: {@code DEVICE}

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
package com.kbieum.backend.auth.gate;

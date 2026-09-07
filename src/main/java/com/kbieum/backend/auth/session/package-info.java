/**
 * <b>auth.session — 로그인 세션과 토큰 (레인 C)</b>
 *
 * <p>{@code AUTH_SESSION}. Access 30분 / Refresh 14일, 해시로 저장.
 * <b>Refresh Token rotation</b> — 갱신 때마다 재발급하고 이전 것을 {@code revoked_at}으로 무효화.
 *
 * <p>Spring Security는 <b>JWT 필터 하나</b>만 둔다(STATELESS, CSRF off).
 * 필터가 보는 것은 로그인 세션 하나이고, {@code X-Device-Id} 검증도 여기서 한다.
 *
 * <p>⚠️ <b>{@code AuthenticationEntryPoint}를 등록해 Security 기본 401을 공통 에러 형식으로
 * 바꾼다.</b> 안 하면 인증 실패만 응답 모양이 달라져 클라이언트가 두 형식을 다뤄야 한다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: {@code AUTH_SESSION}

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
package com.kbieum.backend.auth.session;

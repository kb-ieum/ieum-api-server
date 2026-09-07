/**
 * <b>auth — 인증 (레인 C)</b>
 *
 * <p>★ <b>인증이 세 계층이고 서로를 대체하지 않는다</b>:
 * (1) 로그인 세션(JWT 필터) (2) 민감정보 게이트(5분, 각 핸들러가 직접)
 * (3) 업무 단계 인증({@code SELF_AUTH} — 실행형 업무 <b>매 건</b>).
 *
 * <p>⚠️ <b>게이트를 막 통과했어도 송금은 {@code SELF_AUTH}를 다시 요구한다.</b>
 *
 * <p>★ <b>인가 규칙은 만들지 않는다</b> — 액터가 시니어 하나뿐이라 권한 분기가 없다.
 * {@code @PreAuthorize}를 쓸 일이 없다.
 *
 * <p>★ <b>재시도는 전부 무제한이고 계정을 잠그지 않는다.</b> 시연 도중 잠기면 데모가 중단된다.
 *
 * <p>소유 레인: <b>C</b><br>
 * 소유 테이블: {@code USER} · {@code DEVICE} · {@code AUTH_CREDENTIAL} · {@code AUTH_SESSION}<br>
 * Flyway 대역: <b>V3xx</b> / 외부 의존: SOLAPI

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
package com.kbieum.backend.auth;

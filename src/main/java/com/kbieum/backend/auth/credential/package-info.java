/**
 * <b>auth.credential — PIN·생체 credential (레인 C)</b>
 *
 * <p>{@code AUTH_CREDENTIAL}. PIN은 <b>BCrypt 해시</b>({@code BCryptPasswordEncoder} 빈을
 * 그대로 쓴다 — 해시를 직접 구현하지 않는다), 생체는 <b>공개키만</b> 서버에 둔다.
 *
 * <p>생체인증은 Android Keystore가 보관한 P-256 개인키로 일회성 challenge에 서명하고,
 * 서버가 이 테이블의 공개키로 {@code SHA256withECDSA} 서명을 검증한다.
 * 공개키는 X.509 DER를 padding 없는 Base64URL로 인코딩한다.
 *
 * <p>★ 원시 생체정보·매칭 결과는 서버로 오지 않는다.
 *
 * <p>소유 레인: <b>C</b> / 소유 테이블: {@code AUTH_CREDENTIAL}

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
package com.kbieum.backend.auth.credential;

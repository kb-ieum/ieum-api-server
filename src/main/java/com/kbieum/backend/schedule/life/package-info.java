/**
 * <b>schedule.life — 생활 일정 (레인 B)</b>
 *
 * <p>★ <b>등록 API가 없다.</b> 등록은 {@code LIFE_01_SCHEDULE} action으로 이뤄진다
 * ({@code ActionHandler} 구현체). 여기 있는 엔드포인트는 조회·수정·삭제뿐이다.
 *
 * <p>★ <b>{@code LIFE_01_SCHEDULE}·{@code LIFE_04_SCHEDULE_EDIT}만 {@code voice_confirm=true}</b>다 —
 * 진입 화면에서 마이크가 열리고 <b>예/아니오만</b> 받는다. 값 수정은 화면뿐이다.
 *
 * <p>★ 시각은 <b>{@code event_date}(DATE, NOT NULL) + {@code event_time}(TIME, nullable)</b>로
 * 나뉘어 있다. "시각 없음"이 VISIT-03 시간 확인 분기의 전제라 <b>등록 시점에 캐묻지 않는다.</b>
 *
 * <p>★ 자동 감지({@code source: "auto"})도 <b>조용히 저장하지 않는다</b> — 등록 전 확인이
 * 필요하다. {@code auto}인 일정을 수정하면 {@code manual}로 바뀐다(다음 동기화가 사용자
 * 수정을 덮어쓰지 않게).
 *
 * <p>소유 레인: <b>B</b> / 소유 테이블: {@code LIFE_SCHEDULE}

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
package com.kbieum.backend.schedule.life;

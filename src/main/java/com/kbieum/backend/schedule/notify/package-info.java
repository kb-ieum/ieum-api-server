/**
 * <b>schedule.notify — 알림 발송 (레인 B)</b>
 *
 * <p>FCM 푸시. 금융 일정은 <b>1일 전 09:00 + 당일 09:00</b>, 개인 일정은 <b>당일 09:00</b>
 * (시각이 있으면 1시간 전 추가). 중복 발송은 {@code SCHEDULE_NOTIFICATION} row로 막는다.
 *
 * <p>{@code POST /devices/fcm-token}이 {@code DEVICE.fcm_token}을 갱신하고, 발송 시 그 값을 읽는다.
 *
 * <p>★ <b>{@code transfer_resolved} 알림도 이 모듈이 보낸다</b>({@code finance}가
 * {@code unknown}을 확정했을 때). 그것이 <b>폴링으로 끝나지 않는 유일한 흐름</b>이다.
 *
 * <p>소유 레인: <b>B</b><br>
 * 소유 테이블: {@code SCHEDULE_NOTIFICATION} (⚠️ {@code DEVICE}는 레인 C 소유 —
 * {@code fcm_token} 읽기는 포트로)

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
package com.kbieum.backend.schedule.notify;

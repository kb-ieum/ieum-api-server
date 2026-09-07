/**
 * <b>conversation.tts — 음성 합성 (레인 A)</b>
 *
 * <p>Typecast REST를 {@code RestClient}로 <b>동기</b> 호출하고, MP3를 로컬 파일시스템에
 * 저장한 뒤 {@code GET /media/tts/{audio_id}.mp3}로 서빙한다.
 *
 * <p>⚠️ 이 경로는 <b>{@code Authorization}이 필요하다</b> — 대화 내용이 담겨 있어 공개 URL로
 * 두지 않는다. 오디오 수명 30분({@code app.tts.audio-ttl}), 만료 시 404.
 *
 * <p>★ <b>TTS 실패는 대화를 끊지 않는다.</b> {@code audio_url: null}로 내려보내면 앱이
 * 말풍선만 표시하고 계속 진행한다.
 *
 * <p>소유 레인: <b>A</b> / 소유 테이블: 없음 (파일시스템)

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
package com.kbieum.backend.conversation.tts;

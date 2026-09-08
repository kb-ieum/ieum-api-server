package com.kbieum.backend.conversation.tts;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.tts.*} — ieum-spec/shared/07-constants.md 6절. 값을 고칠 때 코드를 열지 않는다.
 *
 * @param apiKey     Typecast {@code X-API-KEY}. 없으면 TTS 전체가 불가능하다(합성은 매번
 *                   실패해 {@code audio_url: null}로만 나간다 — 그래도 대화는 끊기지 않는다).
 * @param timeout    합성 요청 타임아웃. 초과 시 실패로 간주하고 재시도하지 않는다(5절).
 * @param format     저장·서빙 오디오 포맷. 지금은 {@code mp3}만 쓴다.
 * @param audioTtl   오디오 파일 수명. 지나면 정리 대상이고 서빙은 404.
 * @param storagePath 오디오를 저장할 로컬 디렉터리.
 * @param voiceId    🔲 미정 — "또렷한 중년 화자". 리허설에서 확정하기 전까지는 비워두고,
 *                   비어 있으면 합성 요청 자체가 실패한다(값을 지어내지 않는다).
 * @param model      Typecast TTS 모델 ID. 🔲 미정 — voiceId와 마찬가지로 리허설에서 확정.
 */
@ConfigurationProperties("app.tts")
public record TtsProperties(
        String apiKey,
        Duration timeout,
        String format,
        Duration audioTtl,
        String storagePath,
        String voiceId,
        String model
) {
}

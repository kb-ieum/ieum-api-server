package com.kbieum.backend.conversation.tts;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * {@code conversation/turn}이 부르는 진입점 — docs/backend/04-conversation-pipeline.md 6절.
 *
 * <p>★ TTS 실패는 대화를 끊지 않는다. 타임아웃·API 오류·직렬화 오류 등 무엇이 나든 여기서
 * 전부 삼키고 {@link Optional#empty()}를 돌려준다 — 호출자는 그걸 {@code audio_url: null}로
 * 내려보내면 된다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TtsService {

    private static final String AUDIO_URL_PREFIX = "/api/v1/media/tts/";

    private final TypecastClient typecastClient;
    private final AudioStore audioStore;
    private final TtsProperties properties;

    /** @return 합성에 성공하면 {@code /api/v1/media/tts/{id}.mp3}, 실패하면 empty. */
    public Optional<String> synthesizeToUrl(String text) {
        try {
            byte[] audio = typecastClient.synthesize(text);
            String audioId = audioStore.save(audio);
            return Optional.of(AUDIO_URL_PREFIX + audioId + "." + properties.format());
        } catch (Exception e) {
            log.warn("TTS 합성 실패 — audio_url: null로 대화를 계속한다: {}", e.toString());
            return Optional.empty();
        }
    }
}

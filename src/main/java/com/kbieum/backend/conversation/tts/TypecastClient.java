package com.kbieum.backend.conversation.tts;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Typecast 동기 TTS REST 호출 — {@code POST https://api.typecast.ai/v1/text-to-speech}.
 * 응답 본문이 오디오 바이트 그대로다(참고: typecast.ai/docs/quickstart).
 *
 * <p>실패(타임아웃 포함)는 여기서 그대로 던진다 — 대화를 끊지 않는 처리는
 * {@link TtsService}의 몫이다. 이 클래스는 "Typecast를 어떻게 부르는가"만 안다.
 */
@Component
@RequiredArgsConstructor
class TypecastClient {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final RestClient typecastRestClient;
    private final TtsProperties properties;

    byte[] synthesize(String text) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        body.put("model", properties.model());
        body.put("voice_id", properties.voiceId());
        body.put("output", Map.of("audio_format", properties.format()));

        return typecastRestClient.post()
                .uri("/v1/text-to-speech")
                .contentType(MediaType.APPLICATION_JSON)
                .body(JSON.writeValueAsString(body))
                .retrieve()
                .body(byte[].class);
    }
}

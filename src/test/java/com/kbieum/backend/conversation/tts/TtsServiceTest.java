package com.kbieum.backend.conversation.tts;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 완료 조건: "5초 타임아웃, 실패 시 audio_url: null + 대화는 계속 진행" — 실제 네트워크
 * 호출 없이 {@link TypecastClient}/{@link AudioStore}를 목으로 세워 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class TtsServiceTest {

    @Mock
    private TypecastClient typecastClient;
    @Mock
    private AudioStore audioStore;

    private final TtsProperties properties =
            new TtsProperties("key", Duration.ofSeconds(5), "mp3", Duration.ofMinutes(30), "./tts-audio", "voice", "model");

    @Test
    void 합성에_성공하면_media_tts_URL을_돌려준다() {
        when(typecastClient.synthesize("안녕하세요")).thenReturn(new byte[] {1, 2, 3});
        when(audioStore.save(any())).thenReturn("abc123");
        TtsService service = new TtsService(typecastClient, audioStore, properties);

        Optional<String> url = service.synthesizeToUrl("안녕하세요");

        assertThat(url).contains("/api/v1/media/tts/abc123.mp3");
    }

    @Test
    void typecast_호출이_실패해도_예외를_던지지_않고_empty를_돌려준다() {
        when(typecastClient.synthesize(any())).thenThrow(new RuntimeException("timeout"));
        TtsService service = new TtsService(typecastClient, audioStore, properties);

        Optional<String> url = service.synthesizeToUrl("안녕하세요");

        assertThat(url).isEmpty();
    }

    @Test
    void 오디오_저장이_실패해도_예외를_던지지_않고_empty를_돌려준다() {
        when(typecastClient.synthesize(any())).thenReturn(new byte[] {1});
        when(audioStore.save(any())).thenThrow(new RuntimeException("disk full"));
        TtsService service = new TtsService(typecastClient, audioStore, properties);

        Optional<String> url = service.synthesizeToUrl("안녕하세요");

        assertThat(url).isEmpty();
    }
}

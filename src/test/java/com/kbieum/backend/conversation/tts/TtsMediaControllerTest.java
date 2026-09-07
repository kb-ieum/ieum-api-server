package com.kbieum.backend.conversation.tts;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * 완료 조건: "Authorization 헤더 없이는 접근 불가", "만료된 오디오 요청 시 404".
 *
 * <p>★ 여기서 검증하는 인증 체크는 {@link TtsMediaController}의 Javadoc에 적었듯 임시
 * 최소 구현(헤더 존재 여부만)이다 — 진짜 JWT 검증이 아니다.
 */
@ExtendWith(MockitoExtension.class)
class TtsMediaControllerTest {

    @Mock
    private AudioStore audioStore;

    @Test
    void Authorization_헤더가_없으면_401이다() {
        TtsMediaController controller = new TtsMediaController(audioStore);

        ResponseEntity<byte[]> response = controller.get("abc123", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void Authorization_헤더가_빈_문자열이면_401이다() {
        TtsMediaController controller = new TtsMediaController(audioStore);

        ResponseEntity<byte[]> response = controller.get("abc123", "   ");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 헤더가_있고_오디오가_있으면_그대로_돌려준다() {
        byte[] audio = {1, 2, 3};
        when(audioStore.read("abc123")).thenReturn(Optional.of(audio));
        TtsMediaController controller = new TtsMediaController(audioStore);

        ResponseEntity<byte[]> response = controller.get("abc123", "Bearer t");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(audio);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo("audio/mpeg");
    }

    @Test
    void 만료됐거나_없는_오디오는_404다() {
        when(audioStore.read("expired")).thenReturn(Optional.empty());
        TtsMediaController controller = new TtsMediaController(audioStore);

        assertThatThrownBy(() -> controller.get("expired", "Bearer t"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 예외_핸들러가_ApiException을_문서화된_형태로_바꾼다() {
        TtsMediaController controller = new TtsMediaController(audioStore);
        ApiException ex = new ApiException(ErrorCode.NOT_FOUND, "오디오를 찾을 수 없음: x");

        ResponseEntity<Map<String, Object>> response = controller.handleApiException(ex);

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        @SuppressWarnings("unchecked")
        Map<String, Object> error = (Map<String, Object>) response.getBody().get("error");
        assertThat(error.get("code")).isEqualTo("NOT_FOUND");
    }
}

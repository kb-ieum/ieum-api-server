package com.kbieum.backend.conversation.tts;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code GET /api/v1/media/tts/{audio_id}.mp3} — ieum-spec/shared/03-api-contract.md 8절.
 *
 * <p>⚠️ <b>임시 인증 체크</b>: {@code Authorization} 헤더가 있는지만 본다. 진짜 JWT
 * 검증(Spring Security 필터 체인)은 아직 이 저장소 어디에도 없다(레인 C, 이슈 #19는
 * DB·영속 계층까지만이라 필터 자체가 없다) — {@link ApiException}이 쓰는
 * {@code ErrorCode}에도 "토큰이 아예 없음"에 맞는 401 항목이 없어서(전부 "있던 토큰이
 * 만료/무효"를 전제한다), 이 클래스는 {@code contract}를 건드리지 않고 헤더 존재
 * 여부만 최소로 검사한다. 실제 필터가 붙으면 이 체크는 지운다.
 */
@RestController
@RequestMapping("/api/v1/media/tts")
@RequiredArgsConstructor
public class TtsMediaController {

    private final AudioStore audioStore;

    @GetMapping("/{audioId}.mp3")
    public ResponseEntity<byte[]> get(
            @PathVariable String audioId,
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        if (authorization == null || authorization.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        byte[] audio = audioStore.read(audioId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "오디오를 찾을 수 없음: " + audioId));

        return ResponseEntity.ok().contentType(MediaType.valueOf("audio/mpeg")).body(audio);
    }

    /** ★ 임시 — {@link com.kbieum.backend.conversation.turn.ActionController}와 같은 이유로 국한 처리. */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        Map<String, Object> body = Map.of("error", Map.of(
                "code", ex.code().name(),
                "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail()
        ));
        return ResponseEntity.status(ex.code().httpStatus()).body(body);
    }
}

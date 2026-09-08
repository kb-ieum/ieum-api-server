package com.kbieum.backend.auth.sms;

import com.kbieum.backend.contract.error.ApiException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /auth/sms/send} · {@code POST /auth/sms/verify} — ieum-spec/shared/04-endpoints.md 1-1절.
 * 가입 전 구간이라 {@code Authorization}은 없고 {@code X-Device-Id}만 필수다.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth/sms")
@RequiredArgsConstructor
public class SmsController {

    private final SmsService smsService;

    @PostMapping("/send")
    public SmsSendResponse send(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody SmsSendRequest request
    ) {
        log.debug("SMS 발송 요청: device={} purpose={}", deviceId, request.purpose());
        return SmsSendResponse.from(smsService.send(request.phoneNumber(), request.purpose()));
    }

    @PostMapping("/verify")
    public SmsVerifyResponse verify(
            @RequestHeader("X-Device-Id") String deviceId,
            @RequestBody SmsVerifyRequest request
    ) {
        log.debug("SMS 검증 요청: device={} purpose={}", deviceId, request.purpose());
        return SmsVerifyResponse.from(smsService.verify(request.phoneNumber(), request.purpose(), request.code()));
    }

    /**
     * ★ 임시 — {@code common/}의 전역 {@code @RestControllerAdvice}가 아직 없다(소유자
     * 미지정, docs/backend/01-architecture.md 6절). {@link com.kbieum.backend.conversation.turn.ActionController}와
     * 같은 임시 방편이다 — 전역 advice가 생기면 지운다.
     */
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

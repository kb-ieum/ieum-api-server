package com.kbieum.backend.auth.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class PinController {
    private final PinService service;

    public PinController(PinService service) {
        this.service = service;
    }

    @PostMapping("/credentials/pin")
    public ResponseEntity<PinCredentialResponse> register(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) PinRequest request) {
        return ResponseEntity.status(201)
                .body(PinCredentialResponse.from(service.register(authorization, deviceId, request)));
    }

    @PostMapping("/login/pin")
    public PinLoginResponse login(
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) PinRequest request) {
        // TODO(finance): 계좌 연동 조회 포트 연결 전까지 합의된 임시 응답 false를 반환한다.
        return PinLoginResponse.from(service.login(deviceId, request), false);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(HttpMessageNotReadableException ex) {
        return handleApiException(new ApiException(ErrorCode.VALIDATION_ERROR, "요청 본문 형식이 올바르지 않습니다"));
    }
}

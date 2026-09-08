package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class SessionController {
    private final AuthSessionService sessionService;

    public SessionController(AuthSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/token/refresh")
    public TokenResponse refresh(@RequestBody(required = false) TokenRefreshRequest request) {
        return TokenResponse.from(sessionService.refresh(request == null ? null : request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        sessionService.logout(bearerToken(authorization), deviceId);
        return ResponseEntity.noContent().build();
    }

    private static String bearerToken(String value) {
        if (value == null || !value.startsWith("Bearer ") || value.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return value.substring(7).trim();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handle(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> invalidBody(HttpMessageNotReadableException ex) {
        return handle(new ApiException(ErrorCode.VALIDATION_ERROR, "요청 본문 형식이 올바르지 않습니다"));
    }
}

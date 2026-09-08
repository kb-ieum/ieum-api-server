package com.kbieum.backend.auth.api;

import com.kbieum.backend.contract.error.*;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class BiometricController {
    private final BiometricService service;
    public BiometricController(BiometricService service) { this.service = service; }

    @PostMapping("/credentials/biometric")
    public ResponseEntity<BiometricCredentialResponse> register(
            @RequestHeader(value="Authorization", required=false) String authorization,
            @RequestHeader(value="X-Device-Id", required=false) String deviceId,
            @RequestBody(required=false) BiometricRegisterRequest request) {
        return ResponseEntity.status(201).body(BiometricCredentialResponse.from(
                service.register(authorization, deviceId, request)));
    }

    @DeleteMapping("/credentials/biometric")
    public ResponseEntity<Void> unregister(
            @RequestHeader(value="Authorization", required=false) String authorization,
            @RequestHeader(value="X-Device-Id", required=false) String deviceId) {
        service.unregister(authorization, deviceId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/biometric/challenges")
    public BiometricChallengeResponse challenge(
            @RequestHeader(value="Authorization", required=false) String authorization,
            @RequestHeader(value="X-Device-Id", required=false) String deviceId,
            @RequestBody(required=false) BiometricChallengeRequest request) {
        return BiometricChallengeResponse.from(service.issueChallenge(
                authorization, deviceId, request == null ? null : request.purpose(),
                request == null ? null : request.actionProgressId()));
    }

    @PostMapping("/login/biometric")
    public PinLoginResponse login(@RequestHeader(value="X-Device-Id", required=false) String deviceId,
                                  @RequestBody(required=false) BiometricLoginRequest request) {
        return PinLoginResponse.from(service.login(deviceId, request), false);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String,Object>> handle(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String,Object>> handleInvalidBody(HttpMessageNotReadableException ex) {
        return handle(new ApiException(ErrorCode.VALIDATION_ERROR, "요청 본문 형식이 올바르지 않습니다"));
    }
}

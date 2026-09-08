package com.kbieum.backend.finance.preference;

import com.kbieum.backend.contract.error.ApiException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favorites")
@RequiredArgsConstructor
public class FavoriteController {
    private final FavoriteService service;

    @GetMapping
    public FavoriteResponse.ListResponse findAll(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return FavoriteResponse.ListResponse.from(service.findAll(authorization, deviceId));
    }

    @PostMapping
    public ResponseEntity<FavoriteResponse> create(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) FavoriteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(FavoriteResponse.from(service.create(authorization, deviceId, request)));
    }

    @DeleteMapping("/{favoriteId}")
    public ResponseEntity<Void> delete(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @PathVariable String favoriteId) {
        service.delete(authorization, deviceId, favoriteId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }
}

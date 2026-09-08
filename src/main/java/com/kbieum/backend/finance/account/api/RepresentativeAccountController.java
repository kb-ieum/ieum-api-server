package com.kbieum.backend.finance.account.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.RepresentativeAccountRequest;
import com.kbieum.backend.finance.account.RepresentativeAccountResponse;
import com.kbieum.backend.finance.account.RepresentativeAccountService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class RepresentativeAccountController {
    private final RepresentativeAccountService service;

    @PutMapping("/representative")
    public RepresentativeAccountResponse change(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) RepresentativeAccountRequest request) {
        Account account = service.change(authorization, deviceId, request);
        return new RepresentativeAccountResponse(account.getAccountId(), account.isRepresentative());
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }
}

package com.kbieum.backend.finance.account.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.finance.account.AccountLinkRequest;
import com.kbieum.backend.finance.account.AccountLinkResponse;
import com.kbieum.backend.finance.account.AccountLinkService;
import com.kbieum.backend.finance.account.ConsentResponse;
import com.kbieum.backend.finance.account.ConsentsResponse;
import com.kbieum.backend.finance.account.LinkableAccountsResponse;
import com.kbieum.backend.finance.account.TransferConsentRequest;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountLinkController {
    private final AccountLinkService service;

    @GetMapping("/linkable")
    public LinkableAccountsResponse linkable(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return LinkableAccountsResponse.from(service.findLinkable(authorization, deviceId));
    }

    @PostMapping("/link")
    public AccountLinkResponse link(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) AccountLinkRequest request) {
        AccountLinkService.AccountLinkResult result = service.link(authorization, deviceId, request);
        return AccountLinkResponse.from(result.accounts(), result.consents());
    }

    @GetMapping("/consents")
    public ConsentsResponse consents(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return ConsentsResponse.from(service.findConsents(authorization, deviceId));
    }

    @PostMapping("/consents/transfer")
    public ConsentResponse renewTransferConsent(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestBody(required = false) TransferConsentRequest request) {
        return ConsentResponse.from(service.renewTransferConsent(authorization, deviceId, request));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException ex) {
        return ResponseEntity.status(ex.code().httpStatus()).body(Map.of("error", Map.of(
                "code", ex.code().name(), "message", ex.getMessage(),
                "detail", ex.detail() == null ? Map.of() : ex.detail())));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidBody(HttpMessageNotReadableException ex) {
        return handleApiException(new ApiException(ErrorCode.VALIDATION_ERROR,
                "요청 본문 형식이 올바르지 않습니다"));
    }
}

package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.error.ApiException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class FinanceInquiryController {
    private final FinanceInquiryService service;

    @GetMapping
    public AccountInquiryResponse accounts(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        FinanceInquiryService.AccountInquiryResult result = service.findAccounts(authorization, deviceId);
        return AccountInquiryResponse.from(result.accounts(), result.transferEnabled());
    }

    @GetMapping("/{accountId}/transactions")
    public TransactionInquiryResponse transactions(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @PathVariable String accountId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return TransactionInquiryResponse.from(
                service.findTransactions(authorization, deviceId, accountId, from, to));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.code().httpStatus()).body(Map.of("error", Map.of(
                "code", exception.code().name(), "message", exception.getMessage(),
                "detail", exception.detail() == null ? Map.of() : exception.detail())));
    }
}

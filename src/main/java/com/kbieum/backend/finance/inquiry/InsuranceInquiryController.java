package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.error.ApiException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/insurances")
@RequiredArgsConstructor
public class InsuranceInquiryController {
    private final FinanceInquiryService service;

    @GetMapping
    public InsuranceInquiryResponse insurances(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId) {
        return InsuranceInquiryResponse.from(service.findInsurances(authorization, deviceId));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.code().httpStatus()).body(Map.of("error", Map.of(
                "code", exception.code().name(), "message", exception.getMessage(),
                "detail", exception.detail() == null ? Map.of() : exception.detail())));
    }
}

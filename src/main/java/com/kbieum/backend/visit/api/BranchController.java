package com.kbieum.backend.visit.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.visit.organization.OrganizationService;
import java.time.LocalDate;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/branches")
@RequiredArgsConstructor
public class BranchController {

    private final OrganizationService organizationService;

    @GetMapping
    public BranchListResponse getBranches(
            @RequestParam Double lat,
            @RequestParam Double lng,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (!Double.isFinite(lat) || !Double.isFinite(lng)
                || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new ApiException(com.kbieum.backend.contract.error.ErrorCode.VALIDATION_ERROR,
                    "유효한 lat, lng가 필요합니다");
        }
        return BranchListResponse.from(organizationService.findBranches(lat, lng, date));
    }

    @GetMapping("/{orgId}/slots")
    public BranchSlotResponse getSlots(
            @PathVariable String orgId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return BranchSlotResponse.from(orgId, date, organizationService.findSlots(orgId, date));
    }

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

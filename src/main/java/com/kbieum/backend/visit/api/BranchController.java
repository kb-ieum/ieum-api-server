package com.kbieum.backend.visit.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.HomeLocationPort;
import com.kbieum.backend.visit.organization.OrganizationService;
import com.kbieum.backend.visit.organization.BranchSearchContextStore;
import java.time.LocalDate;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/branches")
@RequiredArgsConstructor
public class BranchController {

    private final OrganizationService organizationService;
    private final BranchSearchContextStore branchSearchContextStore;
    private final AccountAccessAuthPort accountAccessAuthPort;
    private final HomeLocationPort homeLocationPort;

    @GetMapping
    public BranchListResponse getBranches(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        String userId = authenticate(authorization, deviceId);
        DistanceOrigin origin = resolveDistanceOrigin(userId, lat, lng);
        var branches = organizationService.findBranches(origin.lat(), origin.lng(), date);
        branchSearchContextStore.remember(userId, origin.lat(), origin.lng(), branches);
        return BranchListResponse.from(branches, origin.type());
    }

    @GetMapping("/{orgId}/slots")
    public BranchSlotResponse getSlots(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Device-Id", required = false) String deviceId,
            @PathVariable String orgId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        authenticate(authorization, deviceId);
        return BranchSlotResponse.from(orgId, date, organizationService.findSlots(orgId, date));
    }

    private String authenticate(String authorization, String deviceId) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return accountAccessAuthPort.authenticate(authorization.substring(7).trim(), deviceId);
    }

    private DistanceOrigin resolveDistanceOrigin(String userId, Double lat, Double lng) {
        if ((lat == null) != (lng == null)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "lat과 lng는 함께 보내거나 함께 생략해야 합니다");
        }
        if (lat == null) {
            HomeLocationPort.HomeLocation home = homeLocationPort.findHome(userId)
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                            "등록된 거주지 좌표를 찾을 수 없습니다"));
            return new DistanceOrigin(home.lat(), home.lng(), "home");
        }
        if (!Double.isFinite(lat) || !Double.isFinite(lng)
                || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "유효한 lat, lng가 필요합니다");
        }
        return new DistanceOrigin(lat, lng, "device");
    }

    private record DistanceOrigin(double lat, double lng, String type) {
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

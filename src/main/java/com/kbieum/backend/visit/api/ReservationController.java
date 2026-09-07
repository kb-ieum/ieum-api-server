package com.kbieum.backend.visit.api;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.visit.reservation.ReservationDraft;
import com.kbieum.backend.visit.reservation.ReservationDraftService;
import com.kbieum.backend.visit.reservation.ReservationQueryRepository;
import com.kbieum.backend.visit.reservation.ReservationService;
import java.security.Principal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationDraftService draftService;
    private final ReservationService reservationService;
    private final ReservationQueryRepository reservationQueryRepository;

    @GetMapping
    public ReservationListResponse getReservations(Principal principal) {
        String userId = requireUserId(principal);
        return ReservationListResponse.from(
                reservationQueryRepository.findReservations(userId),
                reservationQueryRepository.findPendingVisits(userId));
    }

    @GetMapping("/draft")
    public ReservationDraftResponse getDraft(Principal principal) {
        ReservationDraft draft = draftService.findByUser(requireUserId(principal))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "예약 초안을 찾을 수 없습니다"));
        return ReservationDraftResponse.from(draft);
    }

    @PatchMapping("/draft")
    public ReservationDraftResponse patchDraft(
            Principal principal,
            @RequestBody ReservationDraftPatchRequest request
    ) {
        if (request == null || !request.hasExactlyOneSelection()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "org_id와 slot_id 중 하나만 보내야 합니다");
        }
        String userId = requireUserId(principal);
        ReservationDraft draft = request.orgId() != null
                ? draftService.changeOrganization(userId, request.orgId())
                : draftService.changeSlot(userId, request.slotId());
        return ReservationDraftResponse.from(draft);
    }

    @PostMapping
    public ResponseEntity<ReservationAcceptedResponse> createReservation(
            Principal principal,
            @RequestBody ReservationCreateRequest request
    ) {
        if (request == null || !request.valid()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "step_progress_id, org_id, slot_id가 필요합니다");
        }
        ReservationAcceptedResponse response = reservationService.confirm(
                requireUserId(principal), request.stepProgressId(), request.orgId(), request.slotId());
        return ResponseEntity.accepted().body(response);
    }

    @DeleteMapping("/{reservationId}")
    public ResponseEntity<ReservationAcceptedResponse> cancelReservation(
            Principal principal,
            @PathVariable String reservationId
    ) {
        return ResponseEntity.accepted().body(
                reservationService.cancel(requireUserId(principal), reservationId));
    }

    private static String requireUserId(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "인증 사용자 정보가 없습니다");
        }
        return principal.getName();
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

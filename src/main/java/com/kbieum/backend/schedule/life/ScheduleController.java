package com.kbieum.backend.schedule.life;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final LifeScheduleService service;

    @GetMapping
    public ScheduleResponse.ListResponse getSchedules(
            Principal principal,
            @RequestParam(required = false) LocalDate from
    ) {
        return service.findAll(requireUserId(principal), from);
    }

    @GetMapping("/{scheduleId}")
    public ScheduleResponse.Detail getSchedule(
            Principal principal,
            @PathVariable String scheduleId
    ) {
        return service.findOne(requireUserId(principal), scheduleId);
    }

    @PatchMapping("/{scheduleId}")
    public ScheduleResponse.Detail updateSchedule(
            Principal principal,
            @PathVariable String scheduleId,
            @RequestBody SchedulePatchRequest request
    ) {
        return service.update(requireUserId(principal), scheduleId, request);
    }

    @DeleteMapping("/{scheduleId}")
    public ResponseEntity<Void> deleteSchedule(
            Principal principal,
            @PathVariable String scheduleId
    ) {
        service.delete(requireUserId(principal), scheduleId);
        return ResponseEntity.noContent().build();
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

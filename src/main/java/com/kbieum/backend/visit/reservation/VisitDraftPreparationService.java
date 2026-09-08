package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.value.ProgressId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 거주지 기반 VISIT-02 초안을 만든 직후 VISIT-03 최적화를 실행하는 B 진입점. */
@Service
@RequiredArgsConstructor
public class VisitDraftPreparationService {

    private final ReservationDraftService reservationDraftService;
    private final VisitOptimizationService visitOptimizationService;

    public Optional<ReservationDraft> prepare(
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId,
            double homeLat,
            double homeLng
    ) {
        return reservationDraftService
                .createFromHome(sessionId, taskInstanceId, stepProgressId, homeLat, homeLng)
                .flatMap(ignored -> reservationDraftService.findBySession(sessionId))
                .flatMap(draft -> visitOptimizationService.optimize(draft.userId()));
    }
}

package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.ProgressId;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 거주지 기반 VISIT-02 초안을 만든 직후 VISIT-03 최적화를 실행하는 B 진입점. */
@Service
@RequiredArgsConstructor
public class VisitDraftPreparationService implements ReservationDraftPort {

    private final ReservationDraftService reservationDraftService;
    private final VisitOptimizationService visitOptimizationService;

    @Override
    public void create(String sessionId, String taskInstanceId, ProgressId stepProgressId) {
        reservationDraftService.create(sessionId, taskInstanceId, stepProgressId);
    }

    @Override
    public Optional<DraftView> createFromHome(
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId,
            double homeLat,
            double homeLng
    ) {
        return prepare(sessionId, taskInstanceId, stepProgressId, homeLat, homeLng)
                .map(VisitDraftPreparationService::toView);
    }

    @Override
    public Optional<DraftView> get(String sessionId) {
        return reservationDraftService.get(sessionId);
    }

    @Override
    public void clear(String sessionId) {
        reservationDraftService.clear(sessionId);
    }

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

   private static DraftView toView(ReservationDraft draft) {
        return new DraftView(draft.taskInstanceId(), draft.stepProgressId(), draft.businessType(),
                draft.orgId(), draft.orgName(), draft.orgAddress(), draft.orgLat(), draft.orgLng(),
                draft.distanceM(), draft.slotId(), draft.visitDatetime(), draft.source(),
                draft.optimizationReason(), draft.timeEstimated(), draft.expectedDurationMin(),
                draft.receiptNumber());
   }
}

package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.port.TurnResumePort;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.visit.api.ReservationAcceptedResponse;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationCommandRepository repository;
    private final ReservationDraftService draftService;
    private final TaskProgressPort taskProgressPort;
    private final TurnResumePort turnResumePort;
    private final SessionStore sessionStore;

    @Value("${app.visit.slot-unit-minutes}")
    private int slotUnitMinutes;

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    @Transactional
    public ReservationAcceptedResponse confirm(
            String userId,
            String stepProgressId,
            String orgId,
            String slotId
    ) {
        ReservationCommandRepository.ReservationContext context =
                repository.findContext(userId, stepProgressId);
        ReservationCommandRepository.ExistingReservation existing =
                repository.findExisting(userId, stepProgressId);
        if (existing != null) {
            return accepted(context, confirmationMessage(existing.orgName(), existing.visitDatetime()));
        }

        ReservationDraft draft = draftService.findByUser(userId)
                .filter(value -> value.stepProgressId().equals(stepProgressId))
                .filter(value -> value.orgId().equals(orgId))
                .filter(value -> value.slotId().equals(slotId))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "요청값과 일치하는 예약 초안을 찾을 수 없습니다"));

        int requiredCount = requiredSlotCount(context.expectedDurationMin());
        List<OrganizationSlot> slots = repository.lockConsecutiveSlots(orgId, slotId, requiredCount);
        // 같은 단계의 동시 확정 요청은 슬롯 잠금 대기 후 선행 트랜잭션의 예약을 재확인한다.
        ReservationCommandRepository.ExistingReservation existingAfterLock =
                repository.findExisting(userId, stepProgressId);
        if (existingAfterLock != null) {
            return accepted(context,
                    confirmationMessage(existingAfterLock.orgName(), existingAfterLock.visitDatetime()));
        }
        if (!valid(slots, orgId, slotId, requiredCount)) {
            draftService.moveToNextAvailable(userId, orgId, slotId);
            throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, "예약하려던 시간이 마감되었습니다");
        }
        if (repository.decrementAvailability(slots) != requiredCount) {
            draftService.moveToNextAvailable(userId, orgId, slotId);
            throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, "예약하려던 시간이 마감되었습니다");
        }

        boolean optimized = "visit03_optimized".equals(draft.source());
        OffsetDateTime visitDatetime = draft.visitDatetime();
        repository.insert(userId, stepProgressId, context.businessType(), visitDatetime,
                optimized, optimized ? draft.optimizationReason() : null, slots);
        taskProgressPort.completeStep(new ProgressId(stepProgressId));
        draftService.clearForUser(userId);
        // ★ ConversationService.dispatchAction·ActionController.complete와 동일한 정리 — 예약
        //   확정은 이 두 경로를 거치지 않고 곧장 turnResumePort로 재개해서, 여기서 안 비우면
        //   세션의 in-progress 업무가 끝난 뒤에도 계속 남아 다음 턴마다 채널 평가가 이미 끝난
        //   업무를 대상으로 실행돼 "업무에 없는 단계입니다" 오류가 난다.
        sessionStore.find(context.sessionId()).ifPresent(s -> s.setInProgressQueueItemId(null));

        return accepted(context, confirmationMessage(draft.orgName(), visitDatetime));
    }

    @Transactional
    public ReservationAcceptedResponse cancel(String userId, String reservationId) {
        ReservationCommandRepository.CancellationContext context =
                repository.lockCancellation(userId, reservationId);
        if ("completed".equals(context.status())) {
            throw new ApiException(ErrorCode.RESERVATION_ALREADY_CANCELLED,
                    "완료된 예약은 취소할 수 없습니다");
        }
        if (!"cancelled".equals(context.status())) {
            repository.restoreAvailability(reservationId);
            repository.markCancelled(reservationId);
        }
        ActionOutcome outcome = new ActionOutcome(
                ActionOutcome.Status.COMPLETED, "네, 취소했어요.", null, List.of());
        String requestId = turnResumePort.resume(
                context.sessionId(), context.actionProgressId(), outcome);
        return new ReservationAcceptedResponse(requestId, pollAfterMs);
    }

    private ReservationAcceptedResponse accepted(
            ReservationCommandRepository.ReservationContext context,
            String message
    ) {
        ActionOutcome outcome = new ActionOutcome(
                ActionOutcome.Status.COMPLETED, message, null, List.of());
        String requestId = turnResumePort.resume(
                context.sessionId(), context.actionProgressId(), outcome);
        return new ReservationAcceptedResponse(requestId, pollAfterMs);
    }

    private int requiredSlotCount(int durationMin) {
        return Math.max(1, (durationMin + slotUnitMinutes - 1) / slotUnitMinutes);
    }

    private static boolean valid(
            List<OrganizationSlot> slots,
            String orgId,
            String startSlotId,
            int expectedCount
    ) {
        if (slots.size() != expectedCount || !slots.getFirst().slotId().equals(startSlotId)) {
            return false;
        }
        OrganizationSlot previous = null;
        for (OrganizationSlot slot : slots) {
            if (!slot.orgId().equals(orgId) || !slot.available()) {
                return false;
            }
            if (previous != null && (!previous.slotDate().equals(slot.slotDate())
                    || !previous.endTime().equals(slot.startTime()))) {
                return false;
            }
            previous = slot;
        }
        return true;
    }

    private static String confirmationMessage(String orgName, OffsetDateTime visitDatetime) {
        OffsetDateTime seoulDatetime = visitDatetime
                .atZoneSameInstant(ZoneId.of("Asia/Seoul"))
                .toOffsetDateTime();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("M월 d일 a h시", Locale.KOREAN);
        String minute = seoulDatetime.getMinute() == 0 ? "" : " " + seoulDatetime.getMinute() + "분";
        return "네, " + orgName + " " + seoulDatetime.format(formatter) + minute
                + "으로 예약했어요. 신분증만 챙겨 가세요.";
    }
}

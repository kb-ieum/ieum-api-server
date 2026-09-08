package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.ReservationDraftPort;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import com.kbieum.backend.visit.organization.SlotAvailabilityService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReservationDraftService implements ReservationDraftPort {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ReservationQueryRepository repository;
    private final SlotAvailabilityService slotAvailabilityService;
    private final Clock clock;
    private final Map<String, ReservationDraft> draftsByUser = new ConcurrentHashMap<>();
    private final Map<String, String> usersBySession = new ConcurrentHashMap<>();

    @Value("${app.visit.slot-unit-minutes}")
    private int slotUnitMinutes;

    @Override
    public void create(String sessionId, String taskInstanceId, ProgressId stepProgressId) {
        ReservationQueryRepository.DraftContext context =
                repository.findDraftContext(taskInstanceId, stepProgressId.value());
        usersBySession.put(sessionId, context.userId());
    }

    @Override
    public Optional<DraftView> createFromHome(
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId,
            double homeLat,
            double homeLng
    ) {
        ReservationQueryRepository.DraftContext context =
                repository.findDraftContext(taskInstanceId, stepProgressId.value());
        ReservationDraft current = draftsByUser.get(context.userId());
        if (isSameUserSelection(current, sessionId, taskInstanceId, stepProgressId)) {
            return Optional.of(toView(current));
        }
        int requiredSlotCount = requiredSlotCount(context.expectedDurationMin());

        return repository.findOrganizations().stream()
                .sorted(Comparator
                        .comparingDouble((ReservationQueryRepository.OrganizationView org) ->
                                distanceM(homeLat, homeLng, org.lat(), org.lng()))
                        .thenComparing(ReservationQueryRepository.OrganizationView::orgId))
                .map(org -> earliestAvailable(org.orgId(), requiredSlotCount)
                        .map(slot -> toDraft(context, sessionId, taskInstanceId, stepProgressId,
                                homeLat, homeLng, org, slot)))
                .flatMap(Optional::stream)
                .findFirst()
                .map(draft -> {
                    draftsByUser.put(draft.userId(), draft);
                    usersBySession.put(sessionId, draft.userId());
                    return new DraftView(draft.orgId(), draft.slotId(), draft.visitDatetime(),
                            draft.source(), draft.optimizationReason(), draft.timeEstimated());
                });
    }

    private static boolean isSameUserSelection(
            ReservationDraft current,
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId
    ) {
        return current != null
                && "user_selected".equals(current.source())
                && current.sessionId().equals(sessionId)
                && current.taskInstanceId().equals(taskInstanceId)
                && current.stepProgressId().equals(stepProgressId.value());
    }

    @Override
    public Optional<DraftView> get(String sessionId) {
        return Optional.ofNullable(usersBySession.get(sessionId))
                .flatMap(this::findByUser)
                .map(draft -> new DraftView(
                        draft.orgId(), draft.slotId(), draft.visitDatetime(), draft.source(),
                        draft.optimizationReason(), draft.timeEstimated()
                ));
    }

    public Optional<ReservationDraft> findByUser(String userId) {
        return Optional.ofNullable(draftsByUser.get(userId));
    }

    Optional<ReservationDraft> findBySession(String sessionId) {
        return Optional.ofNullable(usersBySession.get(sessionId))
                .flatMap(this::findByUser);
    }

    public ReservationDraft changeOrganization(String userId, String orgId) {
        ReservationDraft current = requireDraft(userId);
        ReservationQueryRepository.OrganizationView organization = repository.findOrganization(orgId);
        OrganizationSlot slot = earliestAvailable(orgId, requiredSlotCount(current.expectedDurationMin()))
                .orElseThrow(() -> new ApiException(ErrorCode.SLOT_UNAVAILABLE,
                        "선택한 지점에 연속으로 예약 가능한 시간이 없습니다"));
        ReservationDraft changed = replaceSelection(current, organization, slot);
        draftsByUser.put(userId, changed);
        return changed;
    }

    public ReservationDraft selectOrganization(
            String userId,
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId,
            String orgId,
            double originLat,
            double originLng
    ) {
        ReservationQueryRepository.DraftContext context =
                repository.findDraftContext(taskInstanceId, stepProgressId.value());
        if (!context.userId().equals(userId) || !context.sessionId().equals(sessionId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약할 대면 단계를 찾을 수 없습니다");
        }

        ReservationQueryRepository.OrganizationView organization = repository.findOrganization(orgId);
        OrganizationSlot slot = earliestAvailable(orgId, requiredSlotCount(context.expectedDurationMin()))
                .orElseThrow(() -> new ApiException(ErrorCode.SLOT_UNAVAILABLE,
                        "선택한 지점에 연속으로 예약 가능한 시간이 없습니다"));
        ReservationDraft selected = new ReservationDraft(
                context.userId(), sessionId, taskInstanceId, stepProgressId.value(),
                context.businessType(), context.businessName(), context.expectedDurationMin(), null,
                originLat, originLng, organization.orgId(), organization.name(), organization.address(),
                organization.lat(), organization.lng(),
                (int) Math.round(distanceM(originLat, originLng, organization.lat(), organization.lng())),
                slot.slotId(), visitDatetime(slot), "user_selected", null, false
        );
        draftsByUser.put(userId, selected);
        usersBySession.put(sessionId, userId);
        return selected;
    }

    public ReservationDraft changeSlot(String userId, String slotId) {
        ReservationDraft current = requireDraft(userId);
        OrganizationSlot requested = repository.findSlot(slotId);
        if (!current.orgId().equals(requested.orgId())) {
            throw new ApiException(ErrorCode.NOT_FOUND, "현재 초안 지점의 슬롯이 아닙니다");
        }
        List<OrganizationSlot> sameDay = repository.findSlotsFrom(current.orgId(), requested.slotDate())
                .stream().filter(slot -> slot.slotDate().equals(requested.slotDate())).toList();
        boolean available = slotAvailabilityService
                .findAvailableStarts(sameDay, requiredSlotCount(current.expectedDurationMin()))
                .stream().anyMatch(slot -> slot.slotId().equals(slotId));
        if (!available) {
            throw new ApiException(ErrorCode.SLOT_UNAVAILABLE, "선택한 시간이 예약 불가 상태입니다");
        }
        ReservationQueryRepository.OrganizationView organization = repository.findOrganization(current.orgId());
        ReservationDraft changed = replaceSelection(current, organization, requested);
        draftsByUser.put(userId, changed);
        return changed;
    }

    public void moveToNextAvailable(String userId, String orgId, String currentSlotId) {
        ReservationDraft current = requireDraft(userId);
        OrganizationSlot currentSlot = repository.findSlot(currentSlotId);
        int requiredCount = requiredSlotCount(current.expectedDurationMin());
        OrganizationSlot next = repository.findSlotsFrom(orgId, currentSlot.slotDate()).stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        OrganizationSlot::slotDate, java.util.TreeMap::new,
                        java.util.stream.Collectors.toList()))
                .values().stream()
                .flatMap(slots -> slotAvailabilityService.findAvailableStarts(slots, requiredCount).stream())
                .filter(slot -> slot.slotDate().isAfter(currentSlot.slotDate())
                        || slot.startTime().isAfter(currentSlot.startTime()))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.SLOT_UNAVAILABLE,
                        "다음 예약 가능 시간이 없습니다"));
        ReservationQueryRepository.OrganizationView organization = repository.findOrganization(orgId);
        draftsByUser.put(userId, replaceSelection(current, organization, next));
    }

    public ReservationDraft applyOptimization(
            String userId,
            ReservationQueryRepository.OrganizationView organization,
            OrganizationSlot slot,
            String reason,
            boolean timeEstimated
    ) {
        ReservationDraft current = requireDraft(userId);
        if ("user_selected".equals(current.source())) {
            return current;
        }
        ReservationDraft optimized = new ReservationDraft(
                current.userId(), current.sessionId(), current.taskInstanceId(), current.stepProgressId(),
                current.businessType(), current.businessName(), current.expectedDurationMin(),
                current.receiptNumber(), current.originLat(), current.originLng(), organization.orgId(),
                organization.name(), organization.address(), organization.lat(), organization.lng(),
                (int) Math.round(distanceM(current.originLat(), current.originLng(),
                        organization.lat(), organization.lng())),
                slot.slotId(), visitDatetime(slot), "visit03_optimized", reason, timeEstimated
        );
        draftsByUser.put(userId, optimized);
        return optimized;
    }

    @Override
    public void clear(String sessionId) {
        String userId = usersBySession.remove(sessionId);
        if (userId != null) {
            draftsByUser.remove(userId);
        }
    }

    public void clearForUser(String userId) {
        ReservationDraft removed = draftsByUser.remove(userId);
        if (removed != null) {
            usersBySession.remove(removed.sessionId(), userId);
        }
    }

    private ReservationDraft requireDraft(String userId) {
        ReservationDraft draft = draftsByUser.get(userId);
        if (draft == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약 초안을 찾을 수 없습니다");
        }
        return draft;
    }

    private static DraftView toView(ReservationDraft draft) {
        return new DraftView(draft.orgId(), draft.slotId(), draft.visitDatetime(),
                draft.source(), draft.optimizationReason(), draft.timeEstimated());
    }

    private Optional<OrganizationSlot> earliestAvailable(String orgId, int requiredSlotCount) {
        LocalDate today = LocalDate.now(clock.withZone(SEOUL));
        Map<LocalDate, List<OrganizationSlot>> byDate = repository.findSlotsFrom(orgId, today).stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        OrganizationSlot::slotDate, java.util.TreeMap::new,
                        java.util.stream.Collectors.toList()));
        return byDate.values().stream()
                .flatMap(slots -> slotAvailabilityService.findAvailableStarts(slots, requiredSlotCount).stream())
                .findFirst();
    }

    private ReservationDraft toDraft(
            ReservationQueryRepository.DraftContext context,
            String sessionId,
            String taskInstanceId,
            ProgressId stepProgressId,
            double originLat,
            double originLng,
            ReservationQueryRepository.OrganizationView organization,
            OrganizationSlot slot
    ) {
        return new ReservationDraft(
                context.userId(), sessionId, taskInstanceId, stepProgressId.value(),
                context.businessType(), context.businessName(), context.expectedDurationMin(), null,
                originLat, originLng, organization.orgId(), organization.name(), organization.address(),
                organization.lat(), organization.lng(),
                (int) Math.round(distanceM(originLat, originLng, organization.lat(), organization.lng())),
                slot.slotId(), visitDatetime(slot), "auto_nearest", null, false
        );
    }

    private ReservationDraft replaceSelection(
            ReservationDraft current,
            ReservationQueryRepository.OrganizationView organization,
            OrganizationSlot slot
    ) {
        return new ReservationDraft(
                current.userId(), current.sessionId(), current.taskInstanceId(), current.stepProgressId(),
                current.businessType(), current.businessName(), current.expectedDurationMin(),
                current.receiptNumber(), current.originLat(), current.originLng(), organization.orgId(),
                organization.name(), organization.address(), organization.lat(), organization.lng(),
                (int) Math.round(distanceM(current.originLat(), current.originLng(),
                        organization.lat(), organization.lng())),
                slot.slotId(), visitDatetime(slot), "user_selected", null, false
        );
    }

    private OffsetDateTime visitDatetime(OrganizationSlot slot) {
        return slot.slotDate().atTime(slot.startTime()).atZone(SEOUL).toOffsetDateTime();
    }

    private int requiredSlotCount(int durationMin) {
        return Math.max(1, (durationMin + slotUnitMinutes - 1) / slotUnitMinutes);
    }

    static double distanceM(double lat1, double lng1, double lat2, double lng2) {
        double earthRadiusM = 6_371_000;
        double latDistance = Math.toRadians(lat2 - lat1);
        double lngDistance = Math.toRadians(lng2 - lng1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lngDistance / 2) * Math.sin(lngDistance / 2);
        return earthRadiusM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}

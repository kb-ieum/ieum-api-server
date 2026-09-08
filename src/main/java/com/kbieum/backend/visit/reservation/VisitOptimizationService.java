package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.port.SchedulePort;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import com.kbieum.backend.visit.organization.SlotAvailabilityService;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VisitOptimizationService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SchedulePort schedulePort;
    private final ReservationQueryRepository repository;
    private final SlotAvailabilityService slotAvailabilityService;
    private final ReservationDraftService draftService;
    private final int slotUnitMinutes;
    private final long sameDayGapHours;
    private final double nearbyRadiusM;
    private final long lastSlotMarginMinutes;

    public VisitOptimizationService(
            SchedulePort schedulePort,
            ReservationQueryRepository repository,
            SlotAvailabilityService slotAvailabilityService,
            ReservationDraftService draftService,
            @Value("${app.visit.slot-unit-minutes}") int slotUnitMinutes,
            @Value("${app.visit.same-day-gap-hours}") long sameDayGapHours,
            @Value("${app.visit.nearby-radius-m}") double nearbyRadiusM,
            @Value("${app.visit.last-slot-margin-min}") long lastSlotMarginMinutes
    ) {
        this.schedulePort = schedulePort;
        this.repository = repository;
        this.slotAvailabilityService = slotAvailabilityService;
        this.draftService = draftService;
        this.slotUnitMinutes = slotUnitMinutes;
        this.sameDayGapHours = sameDayGapHours;
        this.nearbyRadiusM = nearbyRadiusM;
        this.lastSlotMarginMinutes = lastSlotMarginMinutes;
    }

    public Optional<ReservationDraft> optimize(String userId) {
        ReservationDraft current = draftService.findByUser(userId).orElse(null);
        if (current == null || "user_selected".equals(current.source())) {
            return Optional.ofNullable(current);
        }

        LocalDate visitDate = current.visitDatetime().atZoneSameInstant(SEOUL).toLocalDate();
        List<SchedulePort.ScheduleView> schedules = schedulePort.findWithAddressOn(userId, visitDate);
        if (schedules.isEmpty()) {
            return Optional.of(current);
        }

        int requiredSlots = requiredSlotCount(current.expectedDurationMin());
        List<Candidate> candidates = new ArrayList<>();
        for (SchedulePort.ScheduleView schedule : schedules) {
            addCandidates(current, schedule, requiredSlots, candidates);
        }
        if (candidates.isEmpty()) {
            return Optional.of(current);
        }

        Candidate best = candidates.stream().min(Comparator
                .comparingDouble(Candidate::distanceM)
                .thenComparingLong(Candidate::timeGapMinutes)
                .thenComparing(candidate -> candidate.organization().orgId()))
                .orElseThrow();
        String day = visitDate.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN) + "요일";
        String reason = day + "에 " + best.schedule().title() + " 가시는 길에 있어서요";
        return Optional.of(draftService.applyOptimization(
                userId, best.organization(), best.slot(), reason, best.timeEstimated()));
    }

    private void addCandidates(
            ReservationDraft current,
            SchedulePort.ScheduleView schedule,
            int requiredSlots,
            List<Candidate> candidates
    ) {
        double currentDistance = ReservationDraftService.distanceM(
                schedule.lat(), schedule.lng(), current.orgLat(), current.orgLng());
        for (ReservationQueryRepository.OrganizationView organization : repository.findOrganizations()) {
            double candidateDistance = ReservationDraftService.distanceM(
                    schedule.lat(), schedule.lng(), organization.lat(), organization.lng());
            if (candidateDistance > nearbyRadiusM || candidateDistance >= currentDistance) {
                continue;
            }
            List<OrganizationSlot> starts = availableStarts(
                    organization.orgId(), schedule.date(), requiredSlots);
            selectSlot(schedule.time(), starts).ifPresent(selection -> candidates.add(new Candidate(
                    schedule, organization, selection.slot(), candidateDistance,
                    selection.timeGapMinutes(), selection.estimated())));
        }
    }

    private List<OrganizationSlot> availableStarts(String orgId, LocalDate date, int requiredSlots) {
        List<OrganizationSlot> sameDay = repository.findSlotsFrom(orgId, date).stream()
                .filter(slot -> slot.slotDate().equals(date))
                .toList();
        return slotAvailabilityService.findAvailableStarts(sameDay, requiredSlots);
    }

    private Optional<SlotSelection> selectSlot(LocalTime scheduleTime, List<OrganizationSlot> starts) {
        if (starts.isEmpty()) {
            return Optional.empty();
        }
        if (scheduleTime == null) {
            LocalTime businessEnd = starts.stream().map(OrganizationSlot::endTime)
                    .max(LocalTime::compareTo).orElseThrow();
            LocalTime latestStart = businessEnd.minusMinutes(lastSlotMarginMinutes);
            return starts.stream()
                    .filter(slot -> !slot.startTime().isAfter(latestStart))
                    .max(Comparator.comparing(OrganizationSlot::startTime))
                    .map(slot -> new SlotSelection(slot, Long.MAX_VALUE, true));
        }
        return starts.stream()
                .map(slot -> new SlotSelection(
                        slot,
                        Math.abs(Duration.between(scheduleTime, slot.startTime()).toMinutes()),
                        false))
                .filter(selection -> selection.timeGapMinutes() <= sameDayGapHours * 60)
                .min(Comparator.comparingLong(SlotSelection::timeGapMinutes)
                        .thenComparing(selection -> selection.slot().startTime()));
    }

    private int requiredSlotCount(int durationMinutes) {
        return Math.max(1, (durationMinutes + slotUnitMinutes - 1) / slotUnitMinutes);
    }

    private record SlotSelection(OrganizationSlot slot, long timeGapMinutes, boolean estimated) {
    }

    private record Candidate(
            SchedulePort.ScheduleView schedule,
            ReservationQueryRepository.OrganizationView organization,
            OrganizationSlot slot,
            double distanceM,
            long timeGapMinutes,
            boolean timeEstimated
    ) {
    }
}

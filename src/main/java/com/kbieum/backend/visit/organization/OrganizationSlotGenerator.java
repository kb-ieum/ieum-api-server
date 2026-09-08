package com.kbieum.backend.visit.organization;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationSlotGenerator {

    private final OrganizationSlotGenerationRepository repository;
    private final Clock clock;
    private final int generationWeeks;
    private final ZoneId zoneId;
    private final LocalTime lunchStart;
    private final LocalTime lunchEnd;

    public OrganizationSlotGenerator(
            OrganizationSlotGenerationRepository repository,
            Clock clock,
            @Value("${app.visit.slot-generation-weeks}") int generationWeeks,
            @Value("${app.visit.slot-generation-zone}") ZoneId zoneId,
            @Value("${app.visit.lunch-start}") LocalTime lunchStart,
            @Value("${app.visit.lunch-end}") LocalTime lunchEnd
    ) {
        this.repository = repository;
        this.clock = clock;
        this.generationWeeks = generationWeeks;
        this.zoneId = zoneId;
        this.lunchStart = lunchStart;
        this.lunchEnd = lunchEnd;
    }

    @Transactional
    public int generateUpcomingSlots() {
        return generateFrom(LocalDate.now(clock.withZone(zoneId)));
    }

    @Transactional
    int generateFrom(LocalDate firstDate) {
        List<WeeklyScheduleTemplate> schedules = repository.findWeeklySchedules();
        int inserted = 0;
        LocalDate endDateExclusive = firstDate.plusWeeks(generationWeeks);

        for (LocalDate date = firstDate; date.isBefore(endDateExclusive); date = date.plusDays(1)) {
            int dayOfWeek = date.getDayOfWeek().getValue() - 1;
            for (WeeklyScheduleTemplate schedule : schedules) {
                if (schedule.dayOfWeek() == dayOfWeek) {
                    inserted += generateDay(schedule, date);
                }
            }
        }
        return inserted;
    }

    private int generateDay(WeeklyScheduleTemplate schedule, LocalDate date) {
        validate(schedule);
        int inserted = 0;
        LocalTime start = schedule.startTime();

        while (!start.plusMinutes(schedule.slotUnitMinutes()).isAfter(schedule.endTime())) {
            LocalTime end = start.plusMinutes(schedule.slotUnitMinutes());
            if (!overlapsLunch(start, end)) {
                String slotId = slotId(schedule.scheduleId(), date, start);
                if (repository.insertIfAbsent(slotId, schedule, date, start, end)) {
                    inserted++;
                }
            }
            start = end;
        }
        return inserted;
    }

    private boolean overlapsLunch(LocalTime start, LocalTime end) {
        return start.isBefore(lunchEnd) && end.isAfter(lunchStart);
    }

    private static void validate(WeeklyScheduleTemplate schedule) {
        if (schedule.dayOfWeek() < 0 || schedule.dayOfWeek() > 6
                || !schedule.startTime().isBefore(schedule.endTime())
                || schedule.slotUnitMinutes() <= 0
                || schedule.capacityPerSlot() <= 0) {
            throw new IllegalStateException("잘못된 지점 주간 일정: " + schedule.scheduleId());
        }
    }

    private static String slotId(String scheduleId, LocalDate date, LocalTime startTime) {
        String source = scheduleId + '|' + date + '|' + startTime;
        return "sl_" + UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
    }
}

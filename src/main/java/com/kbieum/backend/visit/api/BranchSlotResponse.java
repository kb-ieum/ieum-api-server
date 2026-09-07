package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public record BranchSlotResponse(
        @JsonProperty("org_id") String orgId,
        LocalDate date,
        List<Slot> slots
) {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    public static BranchSlotResponse from(String orgId, LocalDate date, List<OrganizationSlot> slots) {
        return new BranchSlotResponse(orgId, date, slots.stream().map(Slot::from).toList());
    }

    public record Slot(
            @JsonProperty("slot_id") String slotId,
            @JsonProperty("start_time") String startTime,
            @JsonProperty("end_time") String endTime,
            @JsonProperty("start_time_display") String startTimeDisplay,
            @JsonProperty("available_count") int availableCount,
            boolean available
    ) {
        private static Slot from(OrganizationSlot slot) {
            return new Slot(
                    slot.slotId(),
                    slot.startTime().format(TIME_FORMATTER),
                    slot.endTime().format(TIME_FORMATTER),
                    displayTime(slot.startTime()),
                    slot.availableCount(),
                    slot.available()
            );
        }

        private static String displayTime(LocalTime time) {
            String period = time.getHour() < 12 ? "오전" : "오후";
            int hour = time.getHour() % 12;
            if (hour == 0) {
                hour = 12;
            }
            return time.getMinute() == 0
                    ? period + " " + hour + "시"
                    : period + " " + hour + "시 " + time.getMinute() + "분";
        }
    }
}

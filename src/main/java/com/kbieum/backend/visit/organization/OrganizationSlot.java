package com.kbieum.backend.visit.organization;

import java.time.LocalTime;
import java.time.LocalDate;

public record OrganizationSlot(
        String slotId,
        String orgId,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        int availableCount
) {
    public boolean available() {
        return availableCount > 0;
    }
}

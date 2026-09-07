package com.kbieum.backend.visit.organization;

import java.time.LocalTime;

public record OrganizationSlot(
        String slotId,
        LocalTime startTime,
        LocalTime endTime,
        int availableCount
) {
    public boolean available() {
        return availableCount > 0;
    }
}

package com.kbieum.backend.visit.organization;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SlotAvailabilityService {

    public List<OrganizationSlot> findAvailableStarts(
            List<OrganizationSlot> slots,
            int requiredSlotCount
    ) {
        if (requiredSlotCount < 1) {
            throw new IllegalArgumentException("필요 슬롯 수는 1 이상이어야 합니다");
        }

        List<OrganizationSlot> ordered = slots.stream()
                .sorted(Comparator.comparing(OrganizationSlot::startTime)
                        .thenComparing(OrganizationSlot::slotId))
                .toList();
        List<OrganizationSlot> availableStarts = new ArrayList<>();

        for (int startIndex = 0; startIndex + requiredSlotCount <= ordered.size(); startIndex++) {
            if (isContinuousAndAvailable(ordered, startIndex, requiredSlotCount)) {
                availableStarts.add(ordered.get(startIndex));
            }
        }
        return List.copyOf(availableStarts);
    }

    private boolean isContinuousAndAvailable(
            List<OrganizationSlot> slots,
            int startIndex,
            int requiredSlotCount
    ) {
        OrganizationSlot first = slots.get(startIndex);
        OrganizationSlot previous = null;

        for (int offset = 0; offset < requiredSlotCount; offset++) {
            OrganizationSlot current = slots.get(startIndex + offset);
            if (!first.orgId().equals(current.orgId())
                    || !first.slotDate().equals(current.slotDate())
                    || !current.available()) {
                return false;
            }
            if (previous != null && !previous.endTime().equals(current.startTime())) {
                return false;
            }
            previous = current;
        }
        return true;
    }
}

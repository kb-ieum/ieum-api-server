package com.kbieum.backend.visit.reservation;

import java.time.OffsetDateTime;

public record ReservationDraft(
        String userId,
        String sessionId,
        String taskInstanceId,
        String stepProgressId,
        String businessType,
        String businessName,
        int expectedDurationMin,
        String receiptNumber,
        double originLat,
        double originLng,
        String orgId,
        String orgName,
        String orgAddress,
        double orgLat,
        double orgLng,
        int distanceM,
        String slotId,
        OffsetDateTime visitDatetime,
        String source,
        String optimizationReason,
        boolean timeEstimated
) {
}

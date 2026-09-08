package com.kbieum.backend.conversation.session;

import java.time.Instant;

/**
 * {@code Session.reservation_draft} — 확정 전 예약 초안. docs/backend/03-database.md 7절.
 *
 * <p>★ {@code RESERVATION} row가 아니다. 슬롯 차감은 {@code FR-S-VISIT-04} 확정에서만
 * 일어난다(docs/backend/10-channel-visit-rules.md 7절) — 이 초안은 세션이 끊기면 그냥 사라진다.
 */
public record ReservationDraft(
        String taskInstanceId,
        String stepProgressId,
        String orgId,
        String slotId,
        Instant visitDatetime,
        ReservationDraftSource source,
        String optimizationReason,
        boolean timeEstimated,
        Instant createdAt
) {
}

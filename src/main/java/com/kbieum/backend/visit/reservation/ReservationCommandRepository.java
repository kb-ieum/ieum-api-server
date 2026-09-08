package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ReservationCommandRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReservationContext findContext(String userId, String stepProgressId) {
        List<ReservationContext> rows = jdbcTemplate.query("""
                SELECT ti.session_id, ti.task_type_id, ts.expected_duration_min,
                       ap.action_progress_id
                FROM task_step_progress tsp
                JOIN task_instance ti ON ti.instance_id = tsp.instance_id
                JOIN task_step ts ON ts.step_id = tsp.step_id
                JOIN action_progress ap
                  ON ap.step_progress_id = tsp.progress_id AND ap.action_id = ts.action_id
                WHERE tsp.progress_id = ? AND ti.user_id = ?
                """, (rs, rowNum) -> new ReservationContext(
                rs.getString("session_id"), rs.getString("task_type_id"),
                rs.getInt("expected_duration_min"),
                new ActionProgressId(rs.getString("action_progress_id"))
        ), stepProgressId, userId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약할 대면 단계를 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    public ExistingReservation findExisting(String userId, String stepProgressId) {
        List<ExistingReservation> rows = jdbcTemplate.query("""
                SELECT r.reservation_id, r.visit_datetime, o.name AS org_name
                FROM reservation r
                JOIN reservation_slot rs
                  ON rs.reservation_id = r.reservation_id AND rs.slot_order = 0
                JOIN org_slot os ON os.slot_id = rs.slot_id
                JOIN organization o ON o.org_id = os.org_id
                WHERE r.user_id = ? AND r.step_progress_id = ?
                """, (rs, rowNum) -> new ExistingReservation(
                rs.getString("reservation_id"),
                rs.getObject("visit_datetime", OffsetDateTime.class),
                rs.getString("org_name")
        ), userId, stepProgressId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public List<OrganizationSlot> lockConsecutiveSlots(String orgId, String startSlotId, int count) {
        SlotPosition start = findSlotPosition(orgId, startSlotId);
        return jdbcTemplate.query("""
                SELECT slot_id, org_id, slot_date, start_time, end_time, available_count
                FROM org_slot
                WHERE org_id = ? AND slot_date = ? AND start_time >= ?
                ORDER BY start_time, slot_id
                LIMIT ?
                FOR UPDATE
                """, (rs, rowNum) -> new OrganizationSlot(
                rs.getString("slot_id"), rs.getString("org_id"),
                rs.getObject("slot_date", LocalDate.class),
                rs.getObject("start_time", java.time.LocalTime.class),
                rs.getObject("end_time", java.time.LocalTime.class),
                rs.getInt("available_count")
        ), orgId, start.date(), start.time(), count);
    }

    public int decrementAvailability(List<OrganizationSlot> slots) {
        String placeholders = String.join(",", java.util.Collections.nCopies(slots.size(), "?"));
        Object[] ids = slots.stream().map(OrganizationSlot::slotId).toArray();
        return jdbcTemplate.update("""
                UPDATE org_slot
                SET available_count = available_count - 1
                WHERE available_count > 0 AND slot_id IN (%s)
                """.formatted(placeholders), ids);
    }

    public String insert(
            String userId,
            String stepProgressId,
            String businessType,
            OffsetDateTime visitDatetime,
            boolean optimized,
            String optimizationReason,
            List<OrganizationSlot> slots
    ) {
        String reservationId = "rs_" + UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("""
                INSERT INTO reservation
                    (reservation_id, user_id, step_progress_id, business_type, status,
                     reserved_at, visit_datetime, optimized_yn, optimization_reason,
                     companion_yn)
                VALUES (?, ?, ?, ?, 'reserved', CURRENT_TIMESTAMP, ?, ?, ?, FALSE)
                """, reservationId, userId, stepProgressId, businessType, visitDatetime,
                optimized, optimizationReason);
        for (int order = 0; order < slots.size(); order++) {
            jdbcTemplate.update("""
                    INSERT INTO reservation_slot (reservation_id, slot_id, slot_order)
                    VALUES (?, ?, ?)
                    """, reservationId, slots.get(order).slotId(), order);
        }
        return reservationId;
    }

    public CancellationContext lockCancellation(String userId, String reservationId) {
        List<CancellationContext> rows = jdbcTemplate.query("""
                SELECT r.status, ti.session_id, ap.action_progress_id
                FROM reservation r
                JOIN task_step_progress tsp ON tsp.progress_id = r.step_progress_id
                JOIN task_instance ti ON ti.instance_id = tsp.instance_id
                JOIN task_step ts ON ts.step_id = tsp.step_id
                JOIN action_progress ap
                  ON ap.step_progress_id = tsp.progress_id AND ap.action_id = ts.action_id
                WHERE r.reservation_id = ? AND r.user_id = ?
                FOR UPDATE OF r
                """, (rs, rowNum) -> new CancellationContext(
                rs.getString("status"), rs.getString("session_id"),
                new ActionProgressId(rs.getString("action_progress_id"))), reservationId, userId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약을 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    /** FIN-13(예약 취소) 전용 — 원 예약을 만든 업무 인스턴스와 무관하게 소유자 확인만 하고 잠근다. */
    public String lockStatus(String userId, String reservationId) {
        List<String> rows = jdbcTemplate.query("""
                SELECT status FROM reservation WHERE reservation_id = ? AND user_id = ? FOR UPDATE
                """, (rs, rowNum) -> rs.getString("status"), reservationId, userId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약을 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    public void restoreAvailability(String reservationId) {
        jdbcTemplate.update("""
                UPDATE org_slot os
                SET available_count = os.available_count + 1
                FROM reservation_slot rs
                WHERE rs.reservation_id = ? AND rs.slot_id = os.slot_id
                """, reservationId);
    }

    public void markCancelled(String reservationId) {
        jdbcTemplate.update("UPDATE reservation SET status = 'cancelled' WHERE reservation_id = ?",
                reservationId);
    }

    private SlotPosition findSlotPosition(String orgId, String slotId) {
        List<SlotPosition> rows = jdbcTemplate.query("""
                SELECT slot_date, start_time
                FROM org_slot
                WHERE org_id = ? AND slot_id = ?
                """, (rs, rowNum) -> new SlotPosition(
                rs.getObject("slot_date", LocalDate.class),
                rs.getObject("start_time", java.time.LocalTime.class)
        ), orgId, slotId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "지점의 예약 슬롯을 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    public record ReservationContext(String sessionId, String businessType,
                                     int expectedDurationMin, ActionProgressId actionProgressId) {
    }

    public record ExistingReservation(String reservationId, OffsetDateTime visitDatetime, String orgName) {
    }

    public record CancellationContext(String status, String sessionId, ActionProgressId actionProgressId) {
    }

    private record SlotPosition(LocalDate date, java.time.LocalTime time) {
    }
}

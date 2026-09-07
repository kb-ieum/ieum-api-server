package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ReservationQueryRepository {

    private final JdbcTemplate jdbcTemplate;

    public DraftContext findDraftContext(String taskInstanceId, String stepProgressId) {
        List<DraftContext> rows = jdbcTemplate.query("""
                SELECT ti.user_id, ti.session_id, ti.task_type_id, tt.name AS business_name,
                       ts.expected_duration_min
                FROM task_instance ti
                JOIN task_type tt ON tt.task_type_id = ti.task_type_id
                JOIN task_step_progress tsp ON tsp.instance_id = ti.instance_id
                JOIN task_step ts ON ts.step_id = tsp.step_id
                WHERE ti.instance_id = ? AND tsp.progress_id = ?
                  AND tsp.status = 'pending'
                  AND ts.expected_duration_min > 0
                """, (rs, rowNum) -> new DraftContext(
                rs.getString("user_id"), rs.getString("session_id"),
                rs.getString("task_type_id"), rs.getString("business_name"),
                rs.getInt("expected_duration_min")
        ), taskInstanceId, stepProgressId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약할 대면 단계를 찾을 수 없습니다");
        }
        return rows.getFirst();
    }

    public List<OrganizationView> findOrganizations() {
        return jdbcTemplate.query("""
                SELECT o.org_id, o.name, p.address, p.lat, p.lng
                FROM organization o
                JOIN place p ON p.place_id = o.place_id
                ORDER BY o.org_id
                """, (rs, rowNum) -> new OrganizationView(
                rs.getString("org_id"), rs.getString("name"), rs.getString("address"),
                rs.getDouble("lat"), rs.getDouble("lng")
        ));
    }

    public OrganizationView findOrganization(String orgId) {
        return findOrganizations().stream()
                .filter(organization -> organization.orgId().equals(orgId))
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "지점을 찾을 수 없음: " + orgId));
    }

    public List<OrganizationSlot> findSlotsFrom(String orgId, LocalDate from) {
        return jdbcTemplate.query("""
                SELECT slot_id, org_id, slot_date, start_time, end_time, available_count
                FROM org_slot
                WHERE org_id = ? AND slot_date >= ?
                ORDER BY slot_date, start_time, slot_id
                """, (rs, rowNum) -> new OrganizationSlot(
                rs.getString("slot_id"), rs.getString("org_id"),
                rs.getObject("slot_date", LocalDate.class),
                rs.getObject("start_time", java.time.LocalTime.class),
                rs.getObject("end_time", java.time.LocalTime.class),
                rs.getInt("available_count")
        ), orgId, from);
    }

    public OrganizationSlot findSlot(String slotId) {
        List<OrganizationSlot> rows = jdbcTemplate.query("""
                SELECT slot_id, org_id, slot_date, start_time, end_time, available_count
                FROM org_slot
                WHERE slot_id = ?
                """, (rs, rowNum) -> new OrganizationSlot(
                rs.getString("slot_id"), rs.getString("org_id"),
                rs.getObject("slot_date", LocalDate.class),
                rs.getObject("start_time", java.time.LocalTime.class),
                rs.getObject("end_time", java.time.LocalTime.class),
                rs.getInt("available_count")
        ), slotId);
        if (rows.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "예약 슬롯을 찾을 수 없음: " + slotId);
        }
        return rows.getFirst();
    }

    public List<ReservationListItem> findReservations(String userId) {
        return jdbcTemplate.query("""
                SELECT r.reservation_id, r.status, r.business_type, tt.name AS business_name,
                       o.org_id, o.name AS org_name, p.address, r.visit_datetime,
                       r.optimized_yn, r.optimization_reason
                FROM reservation r
                JOIN task_type tt ON tt.task_type_id = r.business_type
                JOIN reservation_slot rs
                  ON rs.reservation_id = r.reservation_id AND rs.slot_order = 0
                JOIN org_slot os ON os.slot_id = rs.slot_id
                JOIN organization o ON o.org_id = os.org_id
                JOIN place p ON p.place_id = o.place_id
                WHERE r.user_id = ?
                ORDER BY r.visit_datetime, r.reservation_id
                """, (rs, rowNum) -> new ReservationListItem(
                rs.getString("reservation_id"), rs.getString("status"),
                rs.getString("business_type"), rs.getString("business_name"),
                rs.getString("org_id"), rs.getString("org_name"), rs.getString("address"),
                rs.getObject("visit_datetime", OffsetDateTime.class),
                rs.getBoolean("optimized_yn"), rs.getString("optimization_reason")
        ), userId);
    }

    public List<PendingVisit> findPendingVisits(String userId) {
        return jdbcTemplate.query("""
                SELECT ti.instance_id, tsp.progress_id, ti.task_type_id,
                       tt.name AS business_name
                FROM task_step_progress tsp
                JOIN task_instance ti ON ti.instance_id = tsp.instance_id
                JOIN task_step ts ON ts.step_id = tsp.step_id
                JOIN task_type tt ON tt.task_type_id = ti.task_type_id
                LEFT JOIN reservation r ON r.step_progress_id = tsp.progress_id
                WHERE ti.user_id = ?
                  AND ti.status = 'in_progress'
                  AND tsp.status = 'pending'
                  AND ts.expected_duration_min > 0
                  AND r.reservation_id IS NULL
                ORDER BY ti.created_at, ts.step_order, tsp.progress_id
                """, (rs, rowNum) -> new PendingVisit(
                rs.getString("instance_id"), rs.getString("progress_id"),
                rs.getString("task_type_id"), rs.getString("business_name")
        ), userId);
    }
    public record DraftContext(String userId, String sessionId, String businessType,
                               String businessName, int expectedDurationMin) {
    }

    public record OrganizationView(String orgId, String name, String address, double lat, double lng) {
    }

    public record ReservationListItem(
            String reservationId, String status, String businessType, String businessName,
            String orgId, String orgName, String address, OffsetDateTime visitDatetime,
            boolean optimized, String optimizationReason
    ) {
    }

    public record PendingVisit(
            String taskInstanceId, String stepProgressId, String businessType, String businessName
    ) {
    }
}

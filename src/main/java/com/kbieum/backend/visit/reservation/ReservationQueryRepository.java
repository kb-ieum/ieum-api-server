package com.kbieum.backend.visit.reservation;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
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

    public record DraftContext(String userId, String sessionId, String businessType,
                               String businessName, int expectedDurationMin) {
    }

    public record OrganizationView(String orgId, String name, String address, double lat, double lng) {
    }
}

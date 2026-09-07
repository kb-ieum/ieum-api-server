package com.kbieum.backend.visit.organization;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrganizationSlotRepository {

    private final JdbcTemplate jdbcTemplate;

    public boolean existsOrganization(String orgId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM organization WHERE org_id = ?",
                Integer.class,
                orgId
        );
        return count != null && count > 0;
    }

    public List<OrganizationSlot> findByOrganizationAndDate(String orgId, LocalDate date) {
        return jdbcTemplate.query("""
                SELECT slot_id, org_id, slot_date, start_time, end_time, available_count
                FROM org_slot
                WHERE org_id = ? AND slot_date = ?
                ORDER BY start_time, slot_id
                """, (resultSet, rowNumber) -> new OrganizationSlot(
                resultSet.getString("slot_id"),
                resultSet.getString("org_id"),
                resultSet.getObject("slot_date", java.time.LocalDate.class),
                resultSet.getObject("start_time", java.time.LocalTime.class),
                resultSet.getObject("end_time", java.time.LocalTime.class),
                resultSet.getInt("available_count")
        ), orgId, date);
    }
}

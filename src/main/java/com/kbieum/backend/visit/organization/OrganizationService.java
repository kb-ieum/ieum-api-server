package com.kbieum.backend.visit.organization;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationSlotRepository organizationSlotRepository;

    @Transactional(readOnly = true)
    public List<OrganizationSlot> findSlots(String orgId, LocalDate date) {
        if (!organizationSlotRepository.existsOrganization(orgId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "지점을 찾을 수 없음: " + orgId);
        }
        return organizationSlotRepository.findByOrganizationAndDate(orgId, date);
    }

    @Transactional(readOnly = true)
    public List<BranchDistance> findBranches(double lat, double lng, LocalDate date) {
        return organizationSlotRepository.findBranches(date).stream()
                .map(branch -> new BranchDistance(
                        branch,
                        (int) Math.round(distanceM(lat, lng, branch.lat(), branch.lng()))))
                .sorted(Comparator.comparingInt(BranchDistance::distanceM)
                        .thenComparing(item -> item.branch().orgId()))
                .toList();
    }

    static double distanceM(double lat1, double lng1, double lat2, double lng2) {
        double earthRadiusM = 6_371_000;
        double latDistance = Math.toRadians(lat2 - lat1);
        double lngDistance = Math.toRadians(lng2 - lng1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lngDistance / 2) * Math.sin(lngDistance / 2);
        return earthRadiusM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public record BranchDistance(OrganizationBranch branch, int distanceM) {
    }
}

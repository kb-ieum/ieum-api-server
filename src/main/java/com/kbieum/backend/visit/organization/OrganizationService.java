package com.kbieum.backend.visit.organization;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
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
}

package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.kbieum.backend.visit.organization.OrganizationService;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BranchControllerTest {

    @Mock
    private OrganizationService organizationService;

    @InjectMocks
    private BranchController branchController;

    @Test
    void 슬롯_목록을_API_명세의_표시값으로_변환한다() {
        LocalDate date = LocalDate.of(2026, 9, 15);
        when(organizationService.findSlots("org_1", date)).thenReturn(List.of(
                new OrganizationSlot("sl_1", "org_1", date,
                        LocalTime.of(9, 0), LocalTime.of(9, 30), 2),
                new OrganizationSlot("sl_2", "org_1", date,
                        LocalTime.of(15, 30), LocalTime.of(16, 0), 0)
        ));

        BranchSlotResponse response = branchController.getSlots("org_1", date);

        assertThat(response.orgId()).isEqualTo("org_1");
        assertThat(response.date()).isEqualTo(date);
        assertThat(response.slots()).containsExactly(
                new BranchSlotResponse.Slot("sl_1", "09:00", "09:30", "오전 9시", 2, true),
                new BranchSlotResponse.Slot("sl_2", "15:30", "16:00", "오후 3시 30분", 0, false)
        );
    }
}

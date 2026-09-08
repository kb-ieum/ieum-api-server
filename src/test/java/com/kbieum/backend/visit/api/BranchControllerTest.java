package com.kbieum.backend.visit.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.kbieum.backend.visit.organization.OrganizationService;
import com.kbieum.backend.visit.organization.BranchSearchContextStore;
import com.kbieum.backend.visit.organization.OrganizationBranch;
import com.kbieum.backend.visit.organization.OrganizationSlot;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.HomeLocationPort;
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

    @Mock
    private BranchSearchContextStore branchSearchContextStore;

    @Mock
    private AccountAccessAuthPort accountAccessAuthPort;

    @Mock
    private HomeLocationPort homeLocationPort;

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
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");

        BranchSlotResponse response = branchController.getSlots(
                "Bearer access-token", "device_1", "org_1", date);

        assertThat(response.orgId()).isEqualTo("org_1");
        assertThat(response.date()).isEqualTo(date);
        assertThat(response.slots()).containsExactly(
                new BranchSlotResponse.Slot("sl_1", "09:00", "09:30", "오전 9시", 2, true),
                new BranchSlotResponse.Slot("sl_2", "15:30", "16:00", "오후 3시 30분", 0, false)
        );
    }

    @Test
    void 지점목록을_API_명세의_device_거리와_가용성_표시값으로_변환한다() {
        LocalDate date = LocalDate.of(2026, 9, 15);
        OrganizationBranch branch = new OrganizationBranch(
                "org_1", "울진지점", "울진 주소", 36.99, 129.40, true);
        when(organizationService.findBranches(36.99, 129.40, date))
                .thenReturn(List.of(new OrganizationService.BranchDistance(branch, 820)));

        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");
        BranchListResponse response = branchController.getBranches(
                "Bearer access-token", "device_1", 36.99, 129.40, date);

        assertThat(response.distanceOrigin()).isEqualTo("device");
        assertThat(response.branches()).containsExactly(new BranchListResponse.BranchItem(
                "org_1", "울진지점", "울진 주소", 36.99, 129.40,
                820, "걸어서 10분", true, "이 날 예약 가능", "평일 09:00~16:00"));
        org.mockito.Mockito.verify(branchSearchContextStore)
                .remember("user_1", 36.99, 129.40,
                        List.of(new OrganizationService.BranchDistance(branch, 820)));
    }

    @Test
    void 좌표범위를_벗어나면_검증오류다() {
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");

        assertThatThrownBy(() -> branchController.getBranches(
                "Bearer access-token", "device_1", 91.0, 129.40, LocalDate.of(2026, 9, 15)))
                .isInstanceOf(com.kbieum.backend.contract.error.ApiException.class);
    }

    @Test
    void 기기좌표를_생략하면_거주지좌표로_지점목록을_조회한다() {
        LocalDate date = LocalDate.of(2026, 9, 15);
        OrganizationBranch branch = new OrganizationBranch(
                "org_1", "울진지점", "울진 주소", 36.99, 129.40, true);
        var branches = List.of(new OrganizationService.BranchDistance(branch, 820));
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");
        when(homeLocationPort.findHome("user_1"))
                .thenReturn(java.util.Optional.of(new HomeLocationPort.HomeLocation(36.98, 129.39)));
        when(organizationService.findBranches(36.98, 129.39, date)).thenReturn(branches);

        BranchListResponse response = branchController.getBranches(
                "Bearer access-token", "device_1", null, null, date);

        assertThat(response.distanceOrigin()).isEqualTo("home");
        assertThat(response.branches()).hasSize(1);
        org.mockito.Mockito.verify(branchSearchContextStore)
                .remember("user_1", 36.98, 129.39, branches);
    }

    @Test
    void 기기좌표는_두_값을_함께_보내야한다() {
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");

        assertThatThrownBy(() -> branchController.getBranches(
                "Bearer access-token", "device_1", 36.99, null, LocalDate.of(2026, 9, 15)))
                .isInstanceOf(com.kbieum.backend.contract.error.ApiException.class)
                .hasMessageContaining("함께");
    }

    @Test
    void 기기좌표와_거주지좌표가_모두_없으면_조회할수없다() {
        when(accountAccessAuthPort.authenticate("access-token", "device_1")).thenReturn("user_1");
        when(homeLocationPort.findHome("user_1")).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> branchController.getBranches(
                "Bearer access-token", "device_1", null, null, LocalDate.of(2026, 9, 15)))
                .isInstanceOf(com.kbieum.backend.contract.error.ApiException.class)
                .hasMessageContaining("거주지 좌표");
    }
}

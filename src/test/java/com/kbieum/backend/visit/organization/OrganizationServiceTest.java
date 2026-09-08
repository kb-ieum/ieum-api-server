package com.kbieum.backend.visit.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    @Mock
    private OrganizationSlotRepository organizationSlotRepository;

    @InjectMocks
    private OrganizationService organizationService;

    @Test
    void 만석인_슬롯도_포함해_시작시각순_조회결과를_그대로_반환한다() {
        LocalDate date = LocalDate.of(2026, 9, 15);
        List<OrganizationSlot> slots = List.of(
                new OrganizationSlot("sl_1", "org_1", date,
                        LocalTime.of(9, 0), LocalTime.of(9, 30), 2),
                new OrganizationSlot("sl_2", "org_1", date,
                        LocalTime.of(9, 30), LocalTime.of(10, 0), 0)
        );
        when(organizationSlotRepository.existsOrganization("org_1")).thenReturn(true);
        when(organizationSlotRepository.findByOrganizationAndDate("org_1", date)).thenReturn(slots);

        assertThat(organizationService.findSlots("org_1", date)).containsExactlyElementsOf(slots);
        verify(organizationSlotRepository).findByOrganizationAndDate("org_1", date);
    }

    @Test
    void 없는_지점은_NOT_FOUND다() {
        when(organizationSlotRepository.existsOrganization("org_missing")).thenReturn(false);

        assertThatThrownBy(() -> organizationService.findSlots(
                "org_missing", LocalDate.of(2026, 9, 15)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 기기좌표에서_가까운_지점순으로_예약불가_지점도_함께_반환한다() {
        LocalDate date = LocalDate.of(2026, 9, 15);
        OrganizationBranch far = new OrganizationBranch(
                "org_far", "먼 지점", "먼 주소", 37.1, 127.1, false);
        OrganizationBranch near = new OrganizationBranch(
                "org_near", "가까운 지점", "가까운 주소", 37.001, 127.001, true);
        when(organizationSlotRepository.findBranches(date)).thenReturn(List.of(far, near));

        List<OrganizationService.BranchDistance> result =
                organizationService.findBranches(37.0, 127.0, date);

        assertThat(result).extracting(item -> item.branch().orgId())
                .containsExactly("org_near", "org_far");
        assertThat(result.getFirst().branch().available()).isTrue();
        assertThat(result.getLast().branch().available()).isFalse();
    }
}

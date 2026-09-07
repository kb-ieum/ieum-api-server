package com.kbieum.backend.visit.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotAvailabilityServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 9, 15);

    private final SlotAvailabilityService service = new SlotAvailabilityService();

    @Test
    void 필요한_N칸이_모두_연속이고_자리가_있을_때만_시작슬롯으로_반환한다() {
        List<OrganizationSlot> slots = List.of(
                slot("sl_1", 9, 0, 9, 30, 2),
                slot("sl_2", 9, 30, 10, 0, 1),
                slot("sl_3", 10, 0, 10, 30, 0),
                slot("sl_4", 10, 30, 11, 0, 2)
        );

        assertThat(service.findAvailableStarts(slots, 2))
                .extracting(OrganizationSlot::slotId)
                .containsExactly("sl_1");
    }

    @Test
    void 점심처럼_시간이_끊긴_구간은_연속슬롯으로_보지_않는다() {
        List<OrganizationSlot> slots = List.of(
                slot("sl_morning", 11, 30, 12, 0, 2),
                slot("sl_afternoon", 13, 0, 13, 30, 2)
        );

        assertThat(service.findAvailableStarts(slots, 2)).isEmpty();
    }

    @Test
    void 다른_지점이나_다른_날의_슬롯은_이어붙이지_않는다() {
        OrganizationSlot first = slot("sl_1", 9, 0, 9, 30, 2);
        OrganizationSlot otherOrganization = new OrganizationSlot(
                "sl_2", "org_2", DATE, LocalTime.of(9, 30), LocalTime.of(10, 0), 2);
        OrganizationSlot otherDate = new OrganizationSlot(
                "sl_3", "org_1", DATE.plusDays(1), LocalTime.of(9, 30), LocalTime.of(10, 0), 2);

        assertThat(service.findAvailableStarts(List.of(first, otherOrganization), 2)).isEmpty();
        assertThat(service.findAvailableStarts(List.of(first, otherDate), 2)).isEmpty();
    }

    @Test
    void 필요한_슬롯수가_0이면_거부한다() {
        assertThatThrownBy(() -> service.findAvailableStarts(List.of(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private OrganizationSlot slot(
            String slotId,
            int startHour,
            int startMinute,
            int endHour,
            int endMinute,
            int availableCount
    ) {
        return new OrganizationSlot(
                slotId,
                "org_1",
                DATE,
                LocalTime.of(startHour, startMinute),
                LocalTime.of(endHour, endMinute),
                availableCount
        );
    }
}

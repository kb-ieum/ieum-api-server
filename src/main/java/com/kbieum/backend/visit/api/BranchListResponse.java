package com.kbieum.backend.visit.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.visit.organization.OrganizationService.BranchDistance;
import java.util.List;

public record BranchListResponse(
        List<BranchItem> branches,
        @JsonProperty("distance_origin") String distanceOrigin
) {
    public static BranchListResponse from(List<BranchDistance> branches, String distanceOrigin) {
        return new BranchListResponse(branches.stream().map(BranchItem::from).toList(), distanceOrigin);
    }

    public record BranchItem(
            @JsonProperty("org_id") String orgId,
            String name,
            String address,
            double lat,
            double lng,
            @JsonProperty("distance_m") int distanceM,
            @JsonProperty("distance_display") String distanceDisplay,
            boolean available,
            @JsonProperty("availability_display") String availabilityDisplay,
            @JsonProperty("business_hours_display") String businessHoursDisplay
    ) {
        private static BranchItem from(BranchDistance item) {
            var branch = item.branch();
            return new BranchItem(
                    branch.orgId(), branch.name(), branch.address(), branch.lat(), branch.lng(),
                    item.distanceM(), walkingDisplay(item.distanceM()), branch.available(),
                    branch.available() ? "이 날 예약 가능" : "예약 가능한 시간 없음",
                    "평일 09:00~16:00");
        }

        private static String walkingDisplay(int distanceM) {
            int minutes = Math.max(1, (int) Math.round(distanceM / 80.0));
            return "걸어서 " + minutes + "분";
        }
    }
}

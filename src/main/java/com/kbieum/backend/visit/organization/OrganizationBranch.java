package com.kbieum.backend.visit.organization;

public record OrganizationBranch(
        String orgId,
        String name,
        String address,
        double lat,
        double lng,
        boolean available
) {
}

package com.kbieum.backend.visit.organization;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;

/** 사용자가 지점 목록을 조회할 때 사용한 기기 위치와 조회 후보를 보관한다. */
@Component
public class BranchSearchContextStore {

    private final ConcurrentMap<String, SearchContext> contextsByUser = new ConcurrentHashMap<>();

    public void remember(String userId, double lat, double lng, List<OrganizationService.BranchDistance> branches) {
        Set<String> candidateOrgIds = branches.stream()
                .map(item -> item.branch().orgId())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        contextsByUser.put(userId, new SearchContext(lat, lng, candidateOrgIds));
    }

    public Optional<SearchContext> find(String userId) {
        return Optional.ofNullable(contextsByUser.get(userId));
    }

    public record SearchContext(double originLat, double originLng, Set<String> candidateOrgIds) {
        public boolean contains(String orgId) {
            return candidateOrgIds.contains(orgId);
        }
    }
}

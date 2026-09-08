package com.kbieum.backend.finance.account;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InsurancePolicyRepository extends JpaRepository<InsurancePolicy, String> {
    List<InsurancePolicy> findAllByUserIdOrderByCreatedAt(String userId);
}

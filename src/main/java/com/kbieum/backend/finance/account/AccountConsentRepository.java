package com.kbieum.backend.finance.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountConsentRepository extends JpaRepository<AccountConsent, String> {
    List<AccountConsent> findAllByUserIdOrderByConsentType(String userId);
    Optional<AccountConsent> findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(
            String userId, ConsentType consentType);
}

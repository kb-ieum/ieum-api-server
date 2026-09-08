package com.kbieum.backend.finance.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, String> {
    List<Account> findAllByUserIdOrderByCreatedAt(String userId);
    Optional<Account> findByAccountIdAndUserId(String accountId, String userId);
    Optional<Account> findByUserIdAndAccountNumberMasked(String userId, String accountNumberMasked);
    boolean existsByUserId(String userId);
}

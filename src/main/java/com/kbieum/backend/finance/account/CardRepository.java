package com.kbieum.backend.finance.account;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardRepository extends JpaRepository<Card, String> {
    List<Card> findAllByUserIdOrderByCreatedAt(String userId);
    Optional<Card> findByCardIdAndUserId(String cardId, String userId);
}

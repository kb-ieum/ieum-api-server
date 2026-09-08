package com.kbieum.backend.finance.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CardTransactionRepository extends JpaRepository<CardTransaction, String> {
    List<CardTransaction> findAllByCardIdOrderByApprovedAtDesc(String cardId);

    @Query("""
            select coalesce(sum(transaction.amount), 0)
            from CardTransaction transaction
            where transaction.cardId = :cardId
              and transaction.approvedAt >= :from
              and transaction.approvedAt < :to
            """)
    BigDecimal sumAmountByCardIdAndApprovedAtRange(
            @Param("cardId") String cardId,
            @Param("from") Instant from,
            @Param("to") Instant to);
}

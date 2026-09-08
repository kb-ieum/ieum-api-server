package com.kbieum.backend.finance.transfer;

import java.time.Instant;
import java.util.List;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, String> {
    List<FinancialTransaction> findAllByAccountIdAndTransactedAtGreaterThanEqualAndTransactedAtLessThanOrderByTransactedAtDesc(
            String accountId, Instant fromInclusive, Instant toExclusive);

    Optional<FinancialTransaction> findByIdempotencyKey(String idempotencyKey);

    List<FinancialTransaction> findAllByStatusAndUnknownRecheckedAtIsNull(TransactionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select transaction from FinancialTransaction transaction where transaction.transactionId = :id")
    Optional<FinancialTransaction> findByIdForUpdate(@Param("id") String transactionId);

    @Query("""
            select coalesce(sum(transaction.amount), 0)
            from FinancialTransaction transaction
            where transaction.accountId = :accountId
              and transaction.transactionType = '이체'
              and transaction.status = com.kbieum.backend.finance.transfer.TransactionStatus.completed
              and transaction.transactedAt >= :from
              and transaction.transactedAt < :to
            """)
    BigDecimal sumCompletedTransferAmount(
            @Param("accountId") String accountId,
            @Param("from") Instant from,
            @Param("to") Instant to);
}

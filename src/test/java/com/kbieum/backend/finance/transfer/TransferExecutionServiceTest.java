package com.kbieum.backend.finance.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;

class TransferExecutionServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final TransferPort transferPort = mock(TransferPort.class);
    private final TransferExecutionService service = new TransferExecutionService(
            transactions, transferPort,
            new TransferProperties(new BigDecimal("1000000"), new BigDecimal("3000000"),
                    Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(5)),
            Clock.fixed(NOW, ZoneOffset.UTC));
    private final TransferPreparationService.PreparedTransfer prepared =
            new TransferPreparationService.PreparedTransfer("ac_1", "국민은행", "123456789012",
                    "홍○○", new BigDecimal("50000"), null);

    @BeforeEach
    void keepSavedEntityManagedInRepositoryDouble() {
        when(transactions.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void pending을_먼저_저장하고_성공결과와_잔액을_반영한다() {
        when(transactions.findByIdempotencyKey("pg_1")).thenReturn(Optional.empty());
        when(transferPort.transfer(any())).thenReturn(TransferPort.TransferResult.success(
                "provider_1", new BigDecimal("270000")));

        TransferExecutionService.ExecutionResult result =
                service.execute(new ProgressId("pg_1"), "ti_1", prepared);

        assertThat(result.transaction().getStatus()).isEqualTo(TransactionStatus.completed);
        assertThat(result.transaction().getBalanceAfter()).isEqualByComparingTo("270000");
        assertThat(result.reused()).isFalse();
        verify(transactions).saveAndFlush(any());
    }

    @Test
    void 같은_멱등성키는_상태와_무관하게_다시_실행하지_않는다() {
        FinancialTransaction existing = new FinancialTransaction("tx_1", "ac_1", "ti_1",
                "pg_1", new BigDecimal("50000"), "홍○○", null, NOW);
        when(transactions.findByIdempotencyKey("pg_1")).thenReturn(Optional.of(existing));

        TransferExecutionService.ExecutionResult result =
                service.execute(new ProgressId("pg_1"), "ti_1", prepared);

        assertThat(result.reused()).isTrue();
        verify(transferPort, never()).transfer(any());
        verify(transactions, never()).saveAndFlush(any());
    }

    @Test
    void 명시적실패는_failed이고_사유는_DB가_아닌_결과에_담는다() {
        when(transactions.findByIdempotencyKey("pg_1")).thenReturn(Optional.empty());
        when(transferPort.transfer(any())).thenReturn(TransferPort.TransferResult.failed(
                TransferPort.TransferResult.FailureReason.UPSTREAM_ERROR));

        TransferExecutionService.ExecutionResult result =
                service.execute(new ProgressId("pg_1"), "ti_1", prepared);

        assertThat(result.transaction().getStatus()).isEqualTo(TransactionStatus.failed);
        assertThat(result.failureReason()).isEqualTo(TransferPort.TransferResult.FailureReason.UPSTREAM_ERROR);
        assertThat(result.transaction().getBalanceAfter()).isNull();
    }

    @Test
    void 타임아웃은_실패가_아닌_unknown이고_자동재시도하지_않는다() {
        when(transactions.findByIdempotencyKey("pg_1")).thenReturn(Optional.empty());
        when(transferPort.transfer(any())).thenReturn(TransferPort.TransferResult.unknown());

        TransferExecutionService.ExecutionResult result =
                service.execute(new ProgressId("pg_1"), "ti_1", prepared);

        assertThat(result.transaction().getStatus()).isEqualTo(TransactionStatus.unknown);
        verify(transferPort).transfer(any());
        ArgumentCaptor<FinancialTransaction> pending = ArgumentCaptor.forClass(FinancialTransaction.class);
        verify(transactions).saveAndFlush(pending.capture());
    }
}

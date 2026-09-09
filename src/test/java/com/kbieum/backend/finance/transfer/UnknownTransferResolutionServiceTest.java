package com.kbieum.backend.finance.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UnknownTransferResolutionServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:05Z");
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final TransferPort transferPort = mock(TransferPort.class);
    private final TaskProgressPort progress = mock(TaskProgressPort.class);
    private final UnknownTransferResolutionService service = new UnknownTransferResolutionService(
            transactions, transferPort, progress, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void unknown을_한번만_조회하고_성공상태와_업무완료를_반영한다() {
        FinancialTransaction transaction = unknownTransaction();
        when(transactions.findByIdForUpdate("tx_1")).thenReturn(Optional.of(transaction));
        when(transferPort.findResult(new ProgressId("pg_1"), null)).thenReturn(
                TransferPort.TransferResult.success("provider_1", new BigDecimal("270000")));

        service.resolveOnce("tx_1");
        service.resolveOnce("tx_1");

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.completed);
        assertThat(transaction.getUnknownRecheckedAt()).isEqualTo(NOW);
        assertThat(transaction.getProviderTransactionId()).isEqualTo("provider_1");
        verify(transferPort).findResult(new ProgressId("pg_1"), null);
        verify(transferPort, never()).transfer(any());
        verify(progress).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 한번_조회해도_불확실하면_unknown을_유지하고_다시_조회하지_않는다() {
        FinancialTransaction transaction = unknownTransaction();
        when(transactions.findByIdForUpdate("tx_1")).thenReturn(Optional.of(transaction));
        when(transferPort.findResult(any(), any())).thenReturn(TransferPort.TransferResult.unknown());

        service.resolveOnce("tx_1");
        service.resolveOnce("tx_1");

        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.unknown);
        assertThat(transaction.getUnknownRecheckedAt()).isEqualTo(NOW);
        verify(transferPort).findResult(new ProgressId("pg_1"), null);
        verify(progress, never()).completeStep(any());
        verify(progress, never()).failStep(any());
    }

    @Test
    void 조회시각_전에는_아무것도_하지_않는다() {
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "홍길동", null, NOW.minusSeconds(1));
        transaction.markUnknown(NOW.minusSeconds(1), NOW.plusSeconds(4));
        when(transactions.findByIdForUpdate("tx_1")).thenReturn(Optional.of(transaction));

        service.resolveOnce("tx_1");

        verify(transferPort, never()).findResult(any(), any());
    }

    private static FinancialTransaction unknownTransaction() {
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "홍길동", null, NOW.minusSeconds(5));
        transaction.markUnknown(NOW.minusSeconds(5), NOW);
        return transaction;
    }
}

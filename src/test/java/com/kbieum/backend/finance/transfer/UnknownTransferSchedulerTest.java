package com.kbieum.backend.finance.transfer;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;

class UnknownTransferSchedulerTest {
    @Test
    void 기동시_아직_조회하지_않은_unknown을_다시_예약한다() {
        Instant now = Instant.parse("2026-09-08T06:00:05Z");
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "홍길동", null, now.minusSeconds(5));
        transaction.markUnknown(now.minusSeconds(5), now);
        FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
        UnknownTransferResolutionService resolution = mock(UnknownTransferResolutionService.class);
        TaskScheduler taskScheduler = mock(TaskScheduler.class);
        when(transactions.findAllByStatusAndUnknownRecheckedAtIsNull(TransactionStatus.unknown))
                .thenReturn(List.of(transaction));
        UnknownTransferScheduler scheduler = new UnknownTransferScheduler(
                transactions, resolution, taskScheduler, Clock.fixed(now, ZoneOffset.UTC));

        scheduler.restorePendingSchedules();

        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(taskScheduler).schedule(task.capture(), org.mockito.ArgumentMatchers.eq(now));
        task.getValue().run();
        verify(resolution).resolveOnce("tx_1");
    }
}

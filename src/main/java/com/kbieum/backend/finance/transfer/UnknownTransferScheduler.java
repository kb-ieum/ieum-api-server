package com.kbieum.backend.finance.transfer;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class UnknownTransferScheduler {
    private final FinancialTransactionRepository transactions;
    private final UnknownTransferResolutionService resolutionService;
    private final TaskScheduler taskScheduler;
    private final Clock clock;

    public void schedule(FinancialTransaction transaction) {
        Instant dueAt = transaction.getUnknownRecheckDueAt();
        if (dueAt != null) {
            taskScheduler.schedule(() -> resolutionService.resolveOnce(transaction.getTransactionId()),
                    dueAt.isBefore(clock.instant()) ? clock.instant() : dueAt);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restorePendingSchedules() {
        transactions.findAllByStatusAndUnknownRecheckedAtIsNull(TransactionStatus.unknown)
                .forEach(this::schedule);
    }
}

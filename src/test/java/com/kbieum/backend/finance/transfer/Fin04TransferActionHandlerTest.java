package com.kbieum.backend.finance.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class Fin04TransferActionHandlerTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final TransferPreparationService preparation = mock(TransferPreparationService.class);
    private final TransferExecutionService execution = mock(TransferExecutionService.class);
    private final PreparedTransferStore store = new PreparedTransferStore();
    private final TaskProgressPort progress = mock(TaskProgressPort.class);
    private final UnknownTransferScheduler unknownScheduler = mock(UnknownTransferScheduler.class);
    private final Fin04TransferActionHandler handler = new Fin04TransferActionHandler(
            accounts, preparation, execution, store, progress, unknownScheduler);

    @Test
    void 사전검증후_SELF_AUTH를_요구하고_인증후_송금을_실행한다() {
        Account account = new Account("ac_1", "us_1", null, "국민은행", "1234-****-6789", "입출금통장",
                new BigDecimal("320000"), true, Instant.EPOCH, Instant.EPOCH);
        when(accounts.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(account));
        when(accounts.findById("ac_1")).thenReturn(java.util.Optional.of(account));
        var prepared = new TransferPreparationService.PreparedTransfer(
                "ac_1", "국민은행", "123456789012", "홍길동", new BigDecimal("50000"), null);
        when(preparation.prepare(any())).thenReturn(new TransferPreparationService.PreparationResult(
                TransferPreparationService.PreparationResult.Status.READY, null, prepared,
                new BigDecimal("320000")));
        ActionRequest request = request(Map.of());

        ActionOutcome gate = handler.complete(request);

        assertThat(gate.status()).isEqualTo(ActionOutcome.Status.AWAITING_GATE);
        assertThat(gate.next().id()).isEqualTo(ActionId.SELF_AUTH.value());
        assertThat(gate.next().data().get("summary")).isEqualTo(List.of(
                Map.of("label", "받는 분", "value", "홍길동"),
                Map.of("label", "받는 계좌", "value", "1234-**-****12"),
                Map.of("label", "보낼 금액", "value", "50,000원"),
                Map.of("label", "보낸 뒤 잔액", "value", "270,000원")));
        assertThat(gate.next().data().toString()).doesNotContain("123456789012");

        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "홍길동", null, Instant.EPOCH);
        transaction.complete("provider_1", new BigDecimal("270000"),
                Instant.parse("2026-09-09T06:20:00Z"));
        when(execution.execute(any(), any(), any()))
                .thenReturn(new TransferExecutionService.ExecutionResult(transaction, null, false));

        ActionOutcome completed = handler.complete(request(Map.of(
                Fin04TransferActionHandler.COMPLETED_GATE, ActionId.SELF_AUTH.value())));

        assertThat(completed.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertThat(completed.message()).isEqualTo("홍길동님께 50,000원을 보냈어요.");
        assertThat(completed.next().id()).isEqualTo(StateId.TRANSFER_COMPLETED.value());
        assertThat(completed.next().data()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "recipient_name", "홍길동",
                "amount_display", "50,000원",
                "source_account_display", "국민은행 입출금통장 1234-****-6789",
                "balance_after_display", "270,000원",
                "transaction_date_display", "9월 9일 오후 3:20"));
        verify(execution).execute(new ProgressId("pg_1"), "ti_1", prepared);
        verify(progress).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 송금결과가_unknown이면_후속조회만_예약한다() {
        var prepared = new TransferPreparationService.PreparedTransfer(
                "ac_1", "국민은행", "123456789012", "홍길동", new BigDecimal("50000"), null);
        store.put(new ActionProgressId("ap_1"), prepared);
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "홍길동", null, Instant.EPOCH);
        transaction.markUnknown(Instant.EPOCH, Instant.EPOCH.plusSeconds(5));
        when(execution.execute(any(), any(), any()))
                .thenReturn(new TransferExecutionService.ExecutionResult(transaction, null, false));

        ActionOutcome outcome = handler.complete(request(Map.of(
                Fin04TransferActionHandler.COMPLETED_GATE, ActionId.SELF_AUTH.value())));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(unknownScheduler).schedule(transaction);
    }

    private static ActionRequest request(Map<String, Object> transientFields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), Map.of("recipient", "딸", "amount", 50000),
                transientFields);
    }
}

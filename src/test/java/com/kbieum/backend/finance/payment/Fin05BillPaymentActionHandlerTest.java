package com.kbieum.backend.finance.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import com.kbieum.backend.finance.transfer.TransactionStatus;
import com.kbieum.backend.finance.transfer.TransferExecutionService;
import com.kbieum.backend.finance.transfer.UnknownTransferScheduler;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class Fin05BillPaymentActionHandlerTest {
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final BillPaymentPreparationService preparation = mock(BillPaymentPreparationService.class);
    private final TransferExecutionService execution = mock(TransferExecutionService.class);
    private final PreparedBillPaymentStore store = new PreparedBillPaymentStore();
    private final TaskProgressPort progress = mock(TaskProgressPort.class);
    private final UnknownTransferScheduler unknownScheduler = mock(UnknownTransferScheduler.class);
    private final Fin05BillPaymentActionHandler handler = new Fin05BillPaymentActionHandler(
            accounts, preparation, execution, store, progress, unknownScheduler);

    @Test
    void 사전검증후_SELF_AUTH를_요구하고_인증후_한번만_납부한다() {
        Account account = representativeAccount();
        when(accounts.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(account));
        var payment = new BillPaymentPreparationService.PreparedBillPayment(
                "ac_1", "전기요금", new BigDecimal("50000"));
        when(preparation.prepare(any())).thenReturn(new BillPaymentPreparationService.PreparationResult(
                BillPaymentPreparationService.PreparationResult.Status.READY, null, payment,
                new BigDecimal("320000")));

        ActionOutcome gate = handler.complete(requestWithFields(
                Map.of("payee", "전기요금", "amount", 50000)));

        assertThat(handler.supports()).isEqualTo(ActionId.FIN_05_BILLPAY);
        assertThat(gate.status()).isEqualTo(ActionOutcome.Status.AWAITING_GATE);
        assertThat(gate.next().id()).isEqualTo(ActionId.SELF_AUTH.value());
        assertThat(gate.next().data().get("summary").toString()).contains("전기요금", "50,000원", "270,000원");
        verify(execution, never()).execute(any(), any(), any());

        FinancialTransaction transaction = completedTransaction();
        when(execution.execute(any(), any(), any()))
                .thenReturn(new TransferExecutionService.ExecutionResult(transaction, null, false));

        ActionOutcome completed = handler.complete(requestWithFields(
                Map.of("payee", "전기요금", "amount", 50000),
                Map.of("_completed_gate", "SELF_AUTH")));

        assertThat(completed.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertThat(completed.message()).contains("전기요금", "50,000원", "270,000원");
        verify(execution).execute(any(), any(), any());
        verify(progress).completeStep(new ProgressId("pg_1"));
    }

    @Test
    void 필수필드가_없으면_누락필드를_반환하고_잘못된금액은_VALIDATION_ERROR다() {
        ActionRequest missing = new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), Map.of(), Map.of());

        assertThat(handler.complete(missing).missingFields()).containsExactly("payee", "amount");
        assertThatThrownBy(() -> handler.complete(requestWithFields(Map.of("payee", "전기요금", "amount", -1))))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo(ErrorCode.VALIDATION_ERROR));
    }

    @Test
    void 잔액부족은_SELF_AUTH가_아닌_구체적인_대화응답이다() {
        when(accounts.findAllByUserIdOrderByCreatedAt("us_1")).thenReturn(List.of(representativeAccount()));
        when(preparation.prepare(any())).thenReturn(new BillPaymentPreparationService.PreparationResult(
                BillPaymentPreparationService.PreparationResult.Status.FAILED,
                BillPaymentPreparationService.FailureReason.INSUFFICIENT_BALANCE,
                null, new BigDecimal("320000")));

        ActionOutcome outcome = handler.complete(request(Map.of()));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.FAILED);
        assertThat(outcome.next()).isNull();
        assertThat(outcome.message()).contains("320,000원", "500,000원");
    }

    @Test
    void unknown은_중복실행하지않고_후속조회만_예약한다() {
        var payment = new BillPaymentPreparationService.PreparedBillPayment(
                "ac_1", "전기요금", new BigDecimal("50000"));
        store.put(new ActionProgressId("ap_1"), payment);
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "전기요금", null, Instant.EPOCH);
        transaction.markUnknown(Instant.EPOCH, Instant.EPOCH.plusSeconds(5));
        when(execution.execute(any(), any(), any()))
                .thenReturn(new TransferExecutionService.ExecutionResult(transaction, null, false));

        ActionOutcome outcome = handler.complete(request(Map.of("_completed_gate", "SELF_AUTH")));

        assertThat(outcome.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        verify(unknownScheduler).schedule(transaction);
        verify(progress, never()).completeStep(any());
    }

    private static Account representativeAccount() {
        return new Account("ac_1", "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("320000"), true, Instant.EPOCH, Instant.EPOCH);
    }

    private static FinancialTransaction completedTransaction() {
        FinancialTransaction transaction = new FinancialTransaction("tx_1", "ac_1", "ti_1", "pg_1",
                new BigDecimal("50000"), "전기요금", null, Instant.EPOCH);
        transaction.complete("provider_1", new BigDecimal("270000"), Instant.EPOCH);
        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.completed);
        return transaction;
    }

    private static ActionRequest request(Map<String, Object> transientFields) {
        return requestWithFields(Map.of("payee", "전기요금", "amount", 500000), transientFields);
    }

    private static ActionRequest requestWithFields(Map<String, Object> fields) {
        return requestWithFields(fields, Map.of());
    }

    private static ActionRequest requestWithFields(Map<String, Object> fields, Map<String, Object> transientFields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new ProgressId("pg_1"), fields, transientFields);
    }
}

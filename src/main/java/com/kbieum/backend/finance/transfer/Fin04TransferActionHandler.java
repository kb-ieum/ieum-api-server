package com.kbieum.backend.finance.transfer;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.contract.value.StateId;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin04TransferActionHandler implements ActionHandler {
    public static final String COMPLETED_GATE = "_completed_gate";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TRANSACTION_DATE_DISPLAY =
            DateTimeFormatter.ofPattern("M월 d일 a h:mm", Locale.KOREAN);

    private final AccountRepository accounts;
    private final TransferPreparationService preparationService;
    private final TransferExecutionService executionService;
    private final PreparedTransferStore preparedTransfers;
    private final TaskProgressPort taskProgressPort;
    private final UnknownTransferScheduler unknownTransferScheduler;

    @Override
    public ActionId supports() { return ActionId.FIN_04_TRANSFER; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        if (ActionId.SELF_AUTH.value().equals(request.transientFields().get(COMPLETED_GATE))) {
            return execute(request);
        }
        Object recipient = request.fields().get("recipient");
        BigDecimal amount = amount(request.fields().get("amount"));
        if (recipient == null || amount == null) {
            return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT, "송금 정보를 확인해 주세요.", null,
                    recipient == null && amount == null ? List.of("recipient", "amount")
                            : List.of(recipient == null ? "recipient" : "amount"));
        }
        Account source = accounts.findAllByUserIdOrderByCreatedAt(request.userId()).stream()
                .filter(Account::isRepresentative).findFirst().orElse(null);
        if (source == null) return failed("아직 연결된 계좌가 없네요. 계좌부터 연결해 드릴까요?");
        TransferPreparationService.PreparationResult result = preparationService.prepare(
                new TransferPreparationService.PreparationCommand(request.userId(), source.getAccountId(),
                        recipient.toString(), null, null, amount, null));
        if (result.status() == TransferPreparationService.PreparationResult.Status.FAILED) {
            return failed(message(result, amount));
        }
        preparedTransfers.put(request.actionProgressId(), result.transfer());
        Map<String, Object> data = Map.of("label", "본인 확인", "summary", List.of(
                Map.of("label", "받는 분", "value", result.transfer().recipientName()),
                Map.of("label", "받는 계좌", "value", maskAccountNumber(result.transfer().toAccountNumber())),
                Map.of("label", "보낼 금액", "value", money(amount)),
                Map.of("label", "보낸 뒤 잔액", "value", money(result.currentBalance().subtract(amount)))));
        return new ActionOutcome(ActionOutcome.Status.AWAITING_GATE, "확인만 한 번 부탁드려요.",
                NextDirective.ofAction(ActionId.SELF_AUTH, data), List.of());
    }

    private ActionOutcome execute(ActionRequest request) {
        var prepared = preparedTransfers.find(request.actionProgressId())
                .orElseThrow(() -> new IllegalStateException("검증된 송금 정보가 없습니다"));
        var result = executionService.execute(request.progressId(), request.taskInstanceId(), prepared);
        preparedTransfers.remove(request.actionProgressId());
        return switch (result.transaction().getStatus()) {
            case completed -> {
                taskProgressPort.completeStep(request.progressId());
                FinancialTransaction transaction = result.transaction();
                Account source = accounts.findById(prepared.fromAccountId()).orElse(null);
                Map<String, Object> data = Map.of(
                        "recipient_name", prepared.recipientName(),
                        "amount_display", money(prepared.amount()),
                        "source_account_display", sourceAccountDisplay(source),
                        "balance_after_display", money(transaction.getBalanceAfter()),
                        "transaction_date_display", TRANSACTION_DATE_DISPLAY.format(
                                transaction.getTransactedAt().atZone(SEOUL)));
                yield new ActionOutcome(ActionOutcome.Status.COMPLETED,
                        prepared.recipientName() + "님께 " + money(prepared.amount()) + "을 보냈어요.",
                        NextDirective.ofState(StateId.TRANSFER_COMPLETED, data), List.of());
            }
            case unknown -> {
                unknownTransferScheduler.schedule(result.transaction());
                yield new ActionOutcome(ActionOutcome.Status.COMPLETED,
                        "보내는 중인데 확인이 조금 걸리네요. 확인되면 바로 알려드릴게요.", null, List.of());
            }
            case failed, pending -> {
                taskProgressPort.failStep(request.progressId());
                yield failed("지금은 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?");
            }
        };
    }

    private ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }

    private String message(TransferPreparationService.PreparationResult result, BigDecimal requested) {
        return switch (result.failureReason()) {
            case CONSENT_REQUIRED -> "이 계좌는 보내기가 아직 안 되어 있어요. 지금 설정할까요?";
            case INVALID_RECIPIENT -> "그 계좌를 찾을 수 없어요. 번호를 다시 확인해 주시겠어요?";
            case INSUFFICIENT_BALANCE -> "지금 " + integer(result.currentBalance()) + "원 있어서 "
                    + integer(requested) + "원은 어려워요. 얼마 보내드릴까요?";
            case LIMIT_EXCEEDED -> "한 번에 보낼 수 있는 금액을 넘었어요. 나눠서 보내드릴까요?";
            default -> "지금은 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?";
        };
    }

    private static BigDecimal amount(Object value) {
        if (value instanceof Number number) return new BigDecimal(number.toString());
        try { return value == null ? null : new BigDecimal(value.toString()); }
        catch (NumberFormatException exception) { return null; }
    }
    private static String maskAccountNumber(String accountNumber) {
        return accountNumber.substring(0, 4) + "-**-****"
                + accountNumber.substring(accountNumber.length() - 2);
    }
    private static String money(BigDecimal value) { return integer(value) + "원"; }
    private static String sourceAccountDisplay(Account account) {
        if (account == null) return "출금 계좌";
        return account.getBankName() + " " + account.getAccountType() + " " + account.getAccountNumberMasked();
    }
    private static String integer(BigDecimal value) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(value);
    }
}

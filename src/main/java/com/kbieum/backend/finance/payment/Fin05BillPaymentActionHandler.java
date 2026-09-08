package com.kbieum.backend.finance.payment;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountRepository;
import com.kbieum.backend.finance.transfer.TransferExecutionService;
import com.kbieum.backend.finance.transfer.TransferPreparationService;
import com.kbieum.backend.finance.transfer.UnknownTransferScheduler;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin05BillPaymentActionHandler implements ActionHandler {
    private static final String COMPLETED_GATE = "_completed_gate";

    private final AccountRepository accounts;
    private final BillPaymentPreparationService preparationService;
    private final TransferExecutionService executionService;
    private final PreparedBillPaymentStore preparedPayments;
    private final TaskProgressPort taskProgressPort;
    private final UnknownTransferScheduler unknownTransferScheduler;

    @Override
    public ActionId supports() {
        return ActionId.FIN_05_BILLPAY;
    }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        if (ActionId.SELF_AUTH.value().equals(request.transientFields().get(COMPLETED_GATE))) {
            return execute(request);
        }
        Object payee = request.fields().get("payee");
        Object rawAmount = request.fields().get("amount");
        BigDecimal amount = amount(rawAmount);
        if (payee == null || rawAmount == null) {
            return awaitingInput(payee == null, rawAmount == null);
        }
        if (payee.toString().isBlank() || amount == null || amount.signum() <= 0) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "납부기관과 0원보다 큰 금액이 필요합니다");
        }

        Account source = accounts.findAllByUserIdOrderByCreatedAt(request.userId()).stream()
                .filter(Account::isRepresentative).findFirst().orElse(null);
        if (source == null) {
            return failed("아직 연결된 계좌가 없네요. 계좌부터 연결해 드릴까요?");
        }
        var result = preparationService.prepare(new BillPaymentPreparationService.PreparationCommand(
                request.userId(), source.getAccountId(), payee.toString(), amount));
        if (result.status() == BillPaymentPreparationService.PreparationResult.Status.FAILED) {
            return failed(message(result, amount));
        }

        preparedPayments.put(request.actionProgressId(), result.payment());
        Map<String, Object> data = Map.of("label", "본인 확인", "summary", List.of(
                Map.of("label", "납부기관", "value", result.payment().payee()),
                Map.of("label", "납부 금액", "value", money(amount)),
                Map.of("label", "납부 후 잔액", "value", money(result.currentBalance().subtract(amount)))));
        return new ActionOutcome(ActionOutcome.Status.AWAITING_GATE, "확인만 한 번 부탁드려요.",
                NextDirective.ofAction(ActionId.SELF_AUTH, data), List.of());
    }

    private ActionOutcome execute(ActionRequest request) {
        var payment = preparedPayments.find(request.actionProgressId())
                .orElseThrow(() -> new IllegalStateException("검증된 공과금 납부 정보가 없습니다"));
        var transfer = new TransferPreparationService.PreparedTransfer(
                payment.accountId(), null, null, payment.payee(), payment.amount(), null);
        var result = executionService.execute(request.progressId(), request.taskInstanceId(), transfer);
        preparedPayments.remove(request.actionProgressId());
        return switch (result.transaction().getStatus()) {
            case completed -> {
                taskProgressPort.completeStep(request.progressId());
                yield new ActionOutcome(ActionOutcome.Status.COMPLETED,
                        payment.payee() + "에 " + money(payment.amount()) + " 냈어요. 지금 잔액은 "
                                + money(result.transaction().getBalanceAfter()) + "이에요.", null, List.of());
            }
            case unknown -> {
                unknownTransferScheduler.schedule(result.transaction());
                yield new ActionOutcome(ActionOutcome.Status.COMPLETED,
                        "납부 처리 중인데 확인이 조금 걸리네요. 확인되면 바로 알려드릴게요.", null, List.of());
            }
            case failed, pending -> {
                taskProgressPort.failStep(request.progressId());
                yield failed("지금은 납부 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?");
            }
        };
    }

    private static ActionOutcome awaitingInput(boolean payeeMissing, boolean amountMissing) {
        List<String> missing = payeeMissing && amountMissing ? List.of("payee", "amount")
                : List.of(payeeMissing ? "payee" : "amount");
        return new ActionOutcome(ActionOutcome.Status.AWAITING_INPUT,
                "납부 정보를 확인해 주세요.", null, missing);
    }

    private static ActionOutcome failed(String message) {
        return new ActionOutcome(ActionOutcome.Status.FAILED, message, null, List.of());
    }

    private static String message(BillPaymentPreparationService.PreparationResult result, BigDecimal requested) {
        return switch (result.failureReason()) {
            case CONSENT_REQUIRED -> "이 계좌는 납부가 아직 안 되어 있어요. 지금 설정할까요?";
            case INSUFFICIENT_BALANCE -> "지금 " + integer(result.currentBalance()) + "원 있어서 "
                    + integer(requested) + "원은 어려워요. 금액을 다시 확인해 주시겠어요?";
            case LIMIT_EXCEEDED -> "한 번에 납부할 수 있는 금액을 넘었어요. 금액을 다시 확인해 주시겠어요?";
            default -> "지금은 납부 처리가 잘 안 되네요. 잠시 후에 다시 해볼까요?";
        };
    }

    private static BigDecimal amount(Object value) {
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return value == null ? null : new BigDecimal(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String money(BigDecimal value) {
        return integer(value) + "원";
    }

    private static String integer(BigDecimal value) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(value);
    }
}

package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin01AccountInquiryActionHandler implements ActionHandler {
    private final FinanceInquiryService inquiryService;
    private final TaskProgressPort taskProgressPort;

    @Override public ActionId supports() { return ActionId.FIN_01_INQUIRY_ACCOUNT; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        try {
            List<Account> accounts = inquiryService
                    .findAccountsForConversation(request.userId(), request.deviceId()).accounts();
            String requested = stringField(request.fields(), "account");
            List<Account> selected = requested == null
                    ? accounts.stream().filter(Account::isRepresentative).findFirst().stream().toList()
                    : accounts.stream().filter(a -> a.getAccountId().equals(requested)).toList();
            List<Map<String, Object>> items = selected.stream().map(this::item).toList();
            taskProgressPort.completeStep(request.progressId());
            Map<String, Object> empty = items.isEmpty()
                    ? Map.of("message", "아직 연결된 계좌가 없네요.", "action", "LINK_ACCOUNT",
                            "label", "계좌 연결하기") : null;
            String summary = items.isEmpty() ? "조회할 계좌가 없어요."
                    : selected.getFirst().getBankName() + " 통장 잔액이에요";
            return FinanceInquiryActionSupport.completed(summary, "account", summary, items, empty);
        } catch (ApiException exception) {
            if (FinanceInquiryActionSupport.isReauth(exception)) {
                return FinanceInquiryActionSupport.reauth("잔액 확인");
            }
            throw exception;
        }
    }

    private Map<String, Object> item(Account account) {
        List<Map<String, String>> txDisplay = inquiryService
                .findTransactionsForConversation(account.getUserId(), account.getAccountId()).stream()
                .map(this::transactionDisplay).toList();
        List<Map<String, Object>> subItems = txDisplay.isEmpty() ? List.of()
                : List.of(Map.of("display", txDisplay));
        return FinanceInquiryActionSupport.item(account.getBankName() + " " + account.getAccountNumberMasked(),
                List.of(FinanceInquiryActionSupport.display("잔액",
                        FinanceInquiryActionSupport.money(account.getBalance()))), subItems);
    }

    private Map<String, String> transactionDisplay(FinancialTransaction transaction) {
        String sign = "입금".equals(transaction.getTransactionType()) ? "+ " : "- ";
        return FinanceInquiryActionSupport.display(
                FinanceInquiryActionSupport.date(transaction.getTransactedAt()) + " · "
                        + (transaction.getCounterpartyName() == null ? transaction.getTransactionType()
                        : transaction.getCounterpartyName()),
                sign + FinanceInquiryActionSupport.money(transaction.getAmount().abs()));
    }

    private static String stringField(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        return value instanceof String text && !text.isBlank() ? text : null;
    }
}

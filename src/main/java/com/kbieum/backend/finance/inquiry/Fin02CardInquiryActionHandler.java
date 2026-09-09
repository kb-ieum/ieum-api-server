package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.finance.account.CardTransaction;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin02CardInquiryActionHandler implements ActionHandler {
    private final FinanceInquiryService inquiryService;
    private final TaskProgressPort taskProgressPort;

    @Override public ActionId supports() { return ActionId.FIN_02_INQUIRY_CARD; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        try {
            List<FinanceInquiryService.CardInquiryResult> cards = inquiryService
                    .findCardsForConversation(request.userId(), request.deviceId());
            String requested = stringField(request.fields(), "card");
            if (requested != null) {
                cards = cards.stream().filter(result -> result.card().getCardId().equals(requested)).toList();
            }
            List<Map<String, Object>> items = cards.stream().map(this::item).toList();
            taskProgressPort.completeStep(request.progressId());
            Map<String, Object> empty = items.isEmpty()
                    ? Map.of("message", "아직 연결된 카드가 없네요.", "action", "LINK_ACCOUNT",
                            "label", "카드 연결하기") : null;
            String summary = items.isEmpty() ? "조회할 카드가 없어요." : "이번 달 카드 이용내역이에요";
            return FinanceInquiryActionSupport.completed(summary, "card", summary, items, empty);
        } catch (ApiException exception) {
            if (FinanceInquiryActionSupport.isReauth(exception)) {
                return FinanceInquiryActionSupport.reauth("카드 이용내역 확인");
            }
            throw exception;
        }
    }

    private Map<String, Object> item(FinanceInquiryService.CardInquiryResult result) {
        List<Map<String, String>> txDisplay = inquiryService
                .findCardTransactionsForConversation(result.card().getUserId(), result.card().getCardId())
                .stream().map(this::transactionDisplay).toList();
        List<Map<String, Object>> subItems = txDisplay.isEmpty() ? List.of()
                : List.of(Map.of("display", txDisplay));
        return FinanceInquiryActionSupport.item(
                result.card().getCardName() + " " + result.card().getCardNumberMasked(),
                List.of(
                        FinanceInquiryActionSupport.display("이번 달 이용금액",
                                FinanceInquiryActionSupport.money(result.thisMonthAmount())),
                        FinanceInquiryActionSupport.display("결제일",
                                "매월 " + result.card().getPaymentDueDay() + "일")),
                subItems);
    }

    private Map<String, String> transactionDisplay(CardTransaction transaction) {
        return FinanceInquiryActionSupport.display(
                FinanceInquiryActionSupport.date(transaction.getApprovedAt()) + " · "
                        + transaction.getMerchantName(),
                FinanceInquiryActionSupport.money(transaction.getAmount()));
    }

    private static String stringField(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        return value instanceof String text && !text.isBlank() ? text : null;
    }
}

package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.action.ActionHandler;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.port.TaskProgressPort;
import com.kbieum.backend.finance.account.InsurancePolicy;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Fin03InsuranceInquiryActionHandler implements ActionHandler {
    private final FinanceInquiryService inquiryService;
    private final TaskProgressPort taskProgressPort;

    @Override public ActionId supports() { return ActionId.FIN_03_INQUIRY_INSURANCE; }

    @Override
    public ActionOutcome complete(ActionRequest request) {
        try {
            List<InsurancePolicy> policies = inquiryService
                    .findInsurancesForConversation(request.userId(), request.deviceId());
            List<Map<String, Object>> items = policies.stream().map(this::item).toList();
            taskProgressPort.completeStep(request.progressId());
            Map<String, Object> empty = items.isEmpty()
                    ? Map.of("message", "아직 연결된 보험이 없네요.", "action", "LINK_ACCOUNT",
                            "label", "보험 연결하기") : null;
            String summary = items.isEmpty() ? "조회할 보험이 없어요." : "가입한 보험 현황이에요";
            return FinanceInquiryActionSupport.completed(summary, "insurance", summary, items, empty);
        } catch (ApiException exception) {
            if (FinanceInquiryActionSupport.isReauth(exception)) {
                return FinanceInquiryActionSupport.reauth("보험 가입현황 확인");
            }
            throw exception;
        }
    }

    private Map<String, Object> item(InsurancePolicy policy) {
        return FinanceInquiryActionSupport.item(policy.getProductName(), List.of(
                FinanceInquiryActionSupport.display("보험사", policy.getInsurerName()),
                FinanceInquiryActionSupport.display("보험료",
                        FinanceInquiryActionSupport.money(policy.getPremiumAmount())),
                FinanceInquiryActionSupport.display("납부 상태", policy.getPaymentStatus()),
                FinanceInquiryActionSupport.display("다음 납부일",
                        FinanceInquiryActionSupport.date(policy.getNextPaymentDate()))), List.of());
    }
}

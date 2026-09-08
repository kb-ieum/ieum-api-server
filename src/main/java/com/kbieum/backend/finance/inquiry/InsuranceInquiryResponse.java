package com.kbieum.backend.finance.inquiry;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.finance.account.InsurancePolicy;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public record InsuranceInquiryResponse(List<PolicyItem> policies) {
    public static InsuranceInquiryResponse from(List<InsurancePolicy> policies) {
        return new InsuranceInquiryResponse(policies.stream().map(PolicyItem::from).toList());
    }

    public record PolicyItem(
            @JsonProperty("policy_id") String policyId,
            @JsonProperty("insurer_name") String insurerName,
            @JsonProperty("product_name") String productName,
            @JsonProperty("premium_amount") BigDecimal premiumAmount,
            @JsonProperty("premium_amount_display") String premiumAmountDisplay,
            @JsonProperty("payment_status") String paymentStatus,
            @JsonProperty("next_payment_date") LocalDate nextPaymentDate,
            @JsonProperty("next_payment_date_display") String nextPaymentDateDisplay
    ) {
        private static final DateTimeFormatter DATE_DISPLAY =
                DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

        private static PolicyItem from(InsurancePolicy policy) {
            return new PolicyItem(policy.getPolicyId(), policy.getInsurerName(), policy.getProductName(),
                    policy.getPremiumAmount(),
                    NumberFormat.getIntegerInstance(Locale.KOREA).format(policy.getPremiumAmount()) + "원",
                    policy.getPaymentStatus(), policy.getNextPaymentDate(),
                    DATE_DISPLAY.format(policy.getNextPaymentDate()));
        }
    }
}

package com.kbieum.backend.finance.inquiry;

import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.envelope.NextDirective;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.value.StateId;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class FinanceInquiryActionSupport {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private FinanceInquiryActionSupport() {}

    static ActionOutcome completed(String message, String type, String summary,
                                   List<Map<String, Object>> items, Map<String, Object> emptyAction) {
        Map<String, Object> data = new java.util.LinkedHashMap<>();
        data.put("inquiry_type", type);
        data.put("summary", summary);
        data.put("items", items);
        data.put("empty_action", emptyAction);
        return new ActionOutcome(ActionOutcome.Status.COMPLETED, message,
                NextDirective.ofState(StateId.INQUIRY_COMPLETED, data), List.of());
    }

    static ActionOutcome reauth(String resumeHint) {
        return new ActionOutcome(ActionOutcome.Status.COMPLETED,
                "안전한 조회를 위해 본인 확인을 한 번 더 해주세요.",
                NextDirective.ofState(StateId.REAUTH_REQUIRED,
                        Map.of("methods", List.of("BIOMETRIC", "PIN"), "resume_hint", resumeHint)),
                List.of());
    }

    static boolean isReauth(ApiException exception) {
        return exception.code() == ErrorCode.REAUTH_REQUIRED;
    }

    static Map<String, Object> item(String title, List<Map<String, String>> display,
                                    List<Map<String, Object>> subItems) {
        return Map.of("title", title, "display", display, "sub_items", subItems);
    }

    static Map<String, String> display(String label, String value) {
        return Map.of("label", label, "value", value);
    }

    static String money(BigDecimal amount) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원";
    }

    static String date(java.time.Instant instant) {
        return DATE.format(instant.atZone(SEOUL));
    }

    static String date(java.time.LocalDate date) {
        return DATE.format(date);
    }
}

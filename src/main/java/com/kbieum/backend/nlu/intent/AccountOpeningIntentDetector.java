package com.kbieum.backend.nlu.intent;

import java.util.regex.Pattern;

/** 통장·계좌 개설 관련 발화를 결정적으로 감지한다. */
public class AccountOpeningIntentDetector {

    private static final Pattern ACCOUNT_OPENING = Pattern.compile(
            "(?:통장|계좌).{0,12}(?:개설|만들|생성|신규|필요)|"
                    + "(?:개설|만들|생성|신규).{0,12}(?:통장|계좌)");

    public boolean matches(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return ACCOUNT_OPENING.matcher(text.replaceAll("\\s+", " ")).find();
    }
}

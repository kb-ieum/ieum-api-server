package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;

import java.util.Locale;

/**
 * {@code PATCH /actions/{id}/fields}(이슈 #30)의 최소 검증·표시값 생성.
 *
 * <p>★ {@code money}만 실제로 검증한다(숫자 + 양수) — 나머지 타입(text/ref/date/enum/
 * account_no/place/choice)은 값이 왔는지만 본다. 날짜 형식·계좌번호 자릿수 같은 진짜
 * 형식 검증은 그 필드를 실제로 쓰는 도메인(finance·schedule)이 붙을 때 같이 들어오는
 * 게 맞다고 보고 지금은 최소로 둔다.
 */
final class FieldValidation {

    private FieldValidation() {
    }

    /** @throws ApiException {@link ErrorCode#VALIDATION_ERROR} — 타입 불일치·범위 위반. */
    static void validate(String type, Object value) {
        if (value == null) {
            return;
        }
        if ("money".equals(type)) {
            long amount = parseMoney(value);
            if (amount <= 0) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "금액은 0보다 커야 합니다: " + amount);
            }
        }
    }

    /** 서버가 포맷한 표시값. {@code money}는 콤마 + "원", 그 외는 값을 그대로 문자열로. */
    static String display(String type, Object value) {
        if (value == null) {
            return null;
        }
        if ("money".equals(type)) {
            return String.format(Locale.KOREA, "%,d원", parseMoney(value));
        }
        return String.valueOf(value);
    }

    private static long parseMoney(Object value) {
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "금액 형식이 아닙니다: " + value);
        }
    }
}

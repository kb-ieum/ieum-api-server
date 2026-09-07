package com.kbieum.backend.contract.value;

/**
 * 금액. ★ <b>항상 정수(원)</b>. 문자열·소수 금지.
 *
 * <p>계산·검증에는 {@link #won()}을, 화면·음성에는 {@link #display()}를 쓴다.
 * ★ <b>표시 문자열은 서버가 만든다</b> — 앱에 콤마 찍는 코드가 생기는 순간
 * TTS가 말하는 값과 화면 값이 갈라진다.
 */
public record Money(long won) {

    /** {@code "50,000원"} 형태. API의 {@code *_display} 필드에 그대로 실린다. */
    public String display() {
        return String.format("%,d원", won);
    }

    public static Money of(long won) {
        return new Money(won);
    }
}

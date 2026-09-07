package com.kbieum.backend.nlu.postprocess;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 2단계 중 금액 정규화. docs/backend/04-conversation-pipeline.md 2-4절 표의 예시
 * (오만원/5만원/오만 원/50,000원/삼십만원/만원짜리 다섯 장/십오만 삼천원/오십만)를 처리한다.
 *
 * <p>패스 순서가 중요하다 — 가장 구체적인 패턴(짜리+장)부터 처리해 뒤 패턴이 잘못 재해석하지
 * 않게 한다.
 */
final class AmountNormalizer {

    private static final String KOREAN_NUMERAL_CLASS = "[0-9영공일이삼사오육륙칠팔구십백천만억]";

    /** "만원짜리 다섯 장" — 단가(한글 숫자) + 원짜리 + 고유어 수관형사 + 장. */
    private static final Pattern JJARI = Pattern.compile(
            "(" + KOREAN_NUMERAL_CLASS + "+)원짜리\\s*([가-힣]+)\\s*장");

    /** "50,000원" — 아라비아 숫자(콤마 포함) + 원. */
    private static final Pattern ARABIC_WON = Pattern.compile("([0-9][0-9,]*)원");

    /** "오만원" / "오만 원" / "5만원" / "십오만 삼천원" — 한글·아라비아 혼용 + (공백 허용) + 원. */
    private static final Pattern KOREAN_WON = Pattern.compile(
            "((?:" + KOREAN_NUMERAL_CLASS + "+\\s?)+)원(?!짜리)");

    /** "오십만" — 원 없이 단독으로 쓰인 한글 숫자. 만/억 단위가 있을 때만 인식한다(과잉 매칭 방지). */
    private static final Pattern BARE_KOREAN = Pattern.compile(
            "(?<![0-9가-힣])([0-9영공일이삼사오육륙칠팔구십백천]*[만억][0-9영공일이삼사오육륙칠팔구십백천만억]*)(?![0-9가-힣])");

    List<Normalization> normalize(StringBuilder text) {
        List<Normalization> normalizations = new ArrayList<>();
        applyPattern(text, JJARI, matcher -> {
            Integer count = NativeKoreanCounting.VALUES.get(matcher.group(2));
            OptionalLong unitPrice = KoreanNumber.parse(matcher.group(1));
            if (count == null || unitPrice.isEmpty()) {
                return null;
            }
            return String.valueOf(unitPrice.getAsLong() * count) + "원";
        }, normalizations);

        applyPattern(text, ARABIC_WON, matcher -> {
            String digits = matcher.group(1).replace(",", "");
            return digits + "원";
        }, normalizations);

        applyPattern(text, KOREAN_WON, matcher -> {
            String raw = matcher.group(1).replace(" ", "");
            if (raw.chars().allMatch(Character::isDigit)) {
                return null; // 이미 정규화된 아라비아 금액 — ARABIC_WON에서 처리 완료.
            }
            OptionalLong value = KoreanNumber.parse(raw);
            return value.isEmpty() ? null : value.getAsLong() + "원";
        }, normalizations);

        applyPattern(text, BARE_KOREAN, matcher -> {
            OptionalLong value = KoreanNumber.parse(matcher.group(1));
            return value.isEmpty() ? null : String.valueOf(value.getAsLong());
        }, normalizations);

        return normalizations;
    }

    private void applyPattern(StringBuilder text, Pattern pattern, java.util.function.Function<Matcher, String> toReplacement,
                               List<Normalization> normalizations) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder result = new StringBuilder();
        int lastEnd = 0;
        while (matcher.find()) {
            String replacement = toReplacement.apply(matcher);
            if (replacement == null) {
                continue;
            }
            result.append(text, lastEnd, matcher.start());
            result.append(replacement);
            lastEnd = matcher.end();
            normalizations.add(new Normalization(NormalizationType.AMOUNT, matcher.group(), Long.parseLong(replacement.replace("원", ""))));
        }
        result.append(text, lastEnd, text.length());
        text.setLength(0);
        text.append(result);
    }
}

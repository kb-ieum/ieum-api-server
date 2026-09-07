package com.kbieum.backend.nlu.postprocess;

import java.util.Map;
import java.util.OptionalLong;

/**
 * 한자어 숫자(사인 한글 숫자) 문자열을 정수로 변환한다. 억/만 단위로 구간을 나누고,
 * 각 구간 안에서는 십·백·천 단위가 엄격히 내림차순으로만 나오도록 검증한다 — "천천"처럼
 * 잘못된(또는 "천천히" 같은 일반 단어의) 시퀀스를 숫자로 잘못 해석하지 않기 위한 안전장치다.
 */
final class KoreanNumber {

    private static final Map<Character, Integer> DIGITS = Map.ofEntries(
            Map.entry('영', 0), Map.entry('공', 0), Map.entry('일', 1), Map.entry('이', 2), Map.entry('삼', 3),
            Map.entry('사', 4), Map.entry('오', 5), Map.entry('육', 6), Map.entry('륙', 6), Map.entry('칠', 7),
            Map.entry('팔', 8), Map.entry('구', 9)
    );

    private static final Map<Character, Integer> SMALL_UNITS = Map.of('십', 10, '백', 100, '천', 1000);

    /** 여기 순서(억=2, 만=1)가 곧 자릿수 랭크다 — 값이 클수록 상위 단위. */
    private static final char BIG_UNIT_EOK = '억';
    private static final char BIG_UNIT_MAN = '만';
    private static final long EOK_VALUE = 100_000_000L;
    private static final long MAN_VALUE = 10_000L;

    private KoreanNumber() {
    }

    static OptionalLong parse(String token) {
        if (token == null || token.isEmpty()) {
            return OptionalLong.empty();
        }
        int eokIndex = token.indexOf(BIG_UNIT_EOK);
        String afterEok = eokIndex >= 0 ? token.substring(eokIndex + 1) : token;
        String beforeEok = eokIndex >= 0 ? token.substring(0, eokIndex) : "";

        OptionalLong eokPart = eokIndex >= 0 ? parseSegment(beforeEok, true) : OptionalLong.of(0);
        if (eokPart.isEmpty()) {
            return OptionalLong.empty();
        }

        int manIndex = afterEok.indexOf(BIG_UNIT_MAN);
        String beforeMan = manIndex >= 0 ? afterEok.substring(0, manIndex) : "";
        String remainder = manIndex >= 0 ? afterEok.substring(manIndex + 1) : afterEok;

        OptionalLong manPart = manIndex >= 0 ? parseSegment(beforeMan, true) : OptionalLong.of(0);
        OptionalLong remainderPart = parseSegment(remainder, false);
        if (manPart.isEmpty() || remainderPart.isEmpty()) {
            return OptionalLong.empty();
        }

        long total = eokPart.getAsLong() * EOK_VALUE + manPart.getAsLong() * MAN_VALUE + remainderPart.getAsLong();
        return OptionalLong.of(total);
    }

    /**
     * 만/억 구간 하나를 파싱한다. {@code impliedOne}이 true면 빈 문자열은 "1"을 의미한다
     * (예: "만원" 자체는 1만원). 순수 아라비아 숫자면 그대로 파싱한다.
     */
    private static OptionalLong parseSegment(String segment, boolean impliedOne) {
        if (segment.isEmpty()) {
            return OptionalLong.of(impliedOne ? 1 : 0);
        }
        if (segment.chars().allMatch(Character::isDigit)) {
            return OptionalLong.of(Long.parseLong(segment));
        }

        long result = 0;
        int current = 0;
        boolean currentSet = false;
        int lastUnitRank = Integer.MAX_VALUE;
        for (char ch : segment.toCharArray()) {
            if (DIGITS.containsKey(ch)) {
                current = DIGITS.get(ch);
                currentSet = true;
            } else if (SMALL_UNITS.containsKey(ch)) {
                int unitValue = SMALL_UNITS.get(ch);
                int rank = unitValue;
                if (rank >= lastUnitRank) {
                    return OptionalLong.empty();
                }
                result += (long) (currentSet ? current : 1) * unitValue;
                current = 0;
                currentSet = false;
                lastUnitRank = rank;
            } else {
                return OptionalLong.empty();
            }
        }
        result += current;
        return OptionalLong.of(result);
    }
}

package com.kbieum.backend.nlu.postprocess;

/**
 * 완성형 한글 음절을 초성·중성·종성 자모로 분해하고, 분해된 자모 시퀀스 사이의
 * 편집거리(Levenshtein)를 계산한다. {@link TermNormalizer}가 사전 정확 매칭에 실패한 단어에
 * 대해 "오발음/오탈자"로 판단할지 보조 판단하는 데 쓴다.
 */
final class HangulJamo {

    private static final int HANGUL_BASE = 0xAC00;
    private static final int HANGUL_LAST = 0xD7A3;
    private static final int JUNG_COUNT = 21;
    private static final int JONG_COUNT = 28;

    private HangulJamo() {
    }

    /**
     * 문자열을 자모 시퀀스로 분해한다. 완성형 한글이 아닌 문자는 그대로 한 글자로 남긴다.
     */
    static String decompose(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= HANGUL_BASE && ch <= HANGUL_LAST) {
                int code = ch - HANGUL_BASE;
                int cho = code / (JUNG_COUNT * JONG_COUNT);
                int jung = (code / JONG_COUNT) % JUNG_COUNT;
                int jong = code % JONG_COUNT;
                result.append((char) ('ᄀ' + cho));
                result.append((char) ('ᅡ' + jung));
                if (jong > 0) {
                    result.append((char) ('ᆧ' + jong));
                }
            } else {
                result.append(ch);
            }
        }
        return result.toString();
    }

    /**
     * 두 문자열을 자모 단위로 분해한 뒤 Levenshtein 편집거리를 반환한다.
     */
    static int jamoEditDistance(String a, String b) {
        String da = decompose(a);
        String db = decompose(b);
        int[][] dp = new int[da.length() + 1][db.length() + 1];
        for (int i = 0; i <= da.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= db.length(); j++) {
            dp[0][j] = j;
        }
        for (int i = 1; i <= da.length(); i++) {
            for (int j = 1; j <= db.length(); j++) {
                int cost = da.charAt(i - 1) == db.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
            }
        }
        return dp[da.length()][db.length()];
    }
}

package com.kbieum.backend.nlu.postprocess;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 1단계: 금융 용어 사전 정규화. 정확 매칭을 먼저 시도하고, 실패한 단어에 한해 한글 자모
 * 편집거리(≤1, 유일하게 가까운 표준형이 있을 때만)로 보조 판단한다
 * (docs/backend/04-conversation-pipeline.md 2-3절).
 *
 * <p>⚠️ 과잉 치환 방지: 자모 거리 보조 판단은 (1) 토큰 길이 2자 이상, (2) 거리 1 이하로
 * 유일하게 가까운 표준형이 있을 때만 적용한다. 여러 표준형이 동률로 가까우면 치환하지 않는다
 * ("확신이 없으면 치환하지 않는다").
 */
final class TermNormalizer {

    private static final int JAMO_DISTANCE_THRESHOLD = 1;
    private static final int MIN_TOKEN_LENGTH_FOR_FALLBACK = 2;

    /** 자모 거리 보조 판단 대상 — 사전 표준형 중 공백 없는(단일 토큰) 것만. */
    private static final List<String> SINGLE_TOKEN_CANONICAL_TERMS = FinancialTermDictionary.ENTRIES.keySet().stream()
            .filter(term -> !term.contains(" "))
            .toList();

    /** 변형 → 표준형. 긴 변형부터 먼저 치환하도록 길이 내림차순으로 순회한다. */
    private final Map<String, String> variantToCanonical = buildVariantMap();

    private static Map<String, String> buildVariantMap() {
        Map<String, String> map = new TreeMap<>(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()));
        FinancialTermDictionary.ENTRIES.forEach((canonical, variants) ->
                variants.forEach(variant -> map.put(variant, canonical)));
        return map;
    }

    List<Normalization> normalize(StringBuilder text) {
        List<Normalization> normalizations = new ArrayList<>();
        applyExactMatches(text, normalizations);
        applyJamoFallback(text, normalizations);
        return normalizations;
    }

    private void applyExactMatches(StringBuilder text, List<Normalization> normalizations) {
        for (Map.Entry<String, String> entry : variantToCanonical.entrySet()) {
            String variant = entry.getKey();
            String canonical = entry.getValue();
            int index;
            while ((index = text.indexOf(variant)) >= 0) {
                text.replace(index, index + variant.length(), canonical);
                normalizations.add(new Normalization(NormalizationType.TERM, variant, canonical));
            }
        }
    }

    private void applyJamoFallback(StringBuilder text, List<Normalization> normalizations) {
        String[] tokens = text.toString().split(" ", -1);
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.length() < MIN_TOKEN_LENGTH_FOR_FALLBACK || SINGLE_TOKEN_CANONICAL_TERMS.contains(token)) {
                continue;
            }
            String uniqueMatch = findUniqueNearestTerm(token);
            if (uniqueMatch != null) {
                normalizations.add(new Normalization(NormalizationType.TERM, token, uniqueMatch));
                tokens[i] = uniqueMatch;
            }
        }
        text.setLength(0);
        text.append(String.join(" ", tokens));
    }

    /** 거리 ≤1로 유일하게 가장 가까운 표준형이 있으면 반환하고, 동률이거나 없으면 null. */
    private String findUniqueNearestTerm(String token) {
        String bestMatch = null;
        int bestDistance = JAMO_DISTANCE_THRESHOLD + 1;
        int matchesAtBest = 0;
        for (String canonical : SINGLE_TOKEN_CANONICAL_TERMS) {
            int distance = HangulJamo.jamoEditDistance(token, canonical);
            if (distance > JAMO_DISTANCE_THRESHOLD) {
                continue;
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                bestMatch = canonical;
                matchesAtBest = 1;
            } else if (distance == bestDistance) {
                matchesAtBest++;
            }
        }
        return matchesAtBest == 1 ? bestMatch : null;
    }
}

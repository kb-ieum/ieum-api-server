package com.kbieum.backend.nlu.postprocess;

import java.util.Map;

/**
 * 고유어 수관형사 (하나·둘·셋...). "만원짜리 다섯 장"처럼 "N장/N개" 세는 말에 쓰인다.
 * 해커톤 데모 범위상 1~10까지만 다룬다.
 */
final class NativeKoreanCounting {

    static final Map<String, Integer> VALUES = Map.ofEntries(
            Map.entry("하나", 1), Map.entry("한", 1),
            Map.entry("둘", 2), Map.entry("두", 2),
            Map.entry("셋", 3), Map.entry("세", 3),
            Map.entry("넷", 4), Map.entry("네", 4),
            Map.entry("다섯", 5),
            Map.entry("여섯", 6),
            Map.entry("일곱", 7),
            Map.entry("여덟", 8),
            Map.entry("아홉", 9),
            Map.entry("열", 10)
    );

    private NativeKoreanCounting() {
    }
}

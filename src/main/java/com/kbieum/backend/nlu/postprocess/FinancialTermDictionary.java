package com.kbieum.backend.nlu.postprocess;

import java.util.List;
import java.util.Map;

/**
 * 금융 용어 사전 (닫힌 집합). docs/backend/04-conversation-pipeline.md 2-2절의 예시를 그대로
 * 옮겼다. 항목당 표준형 1개 + 오인식 변형 목록이며, 해커톤 범위상 데모 시나리오를 우선 커버한다
 * (2-3절: 사전 규모 30~50개, 우선 데모 시나리오 커버).
 */
final class FinancialTermDictionary {

    /** 표준형 → 오인식 변형 목록. */
    static final Map<String, List<String>> ENTRIES = Map.of(
            "통장 재발급", List.of("통장 재발금", "통장 재발근", "통장 재발굽"),
            "공과금", List.of("공가금", "공까금", "공과 금"),
            "자동이체", List.of("자동이채", "자동 이체"),
            "국민은행", List.of("케이비", "KB", "구민은행", "국민 은행"),
            "적금", List.of("저기 금", "적끔"),
            "이체", List.of("이채"),
            "송금", List.of("송근")
    );

    private FinancialTermDictionary() {
    }
}

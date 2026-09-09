package com.kbieum.backend.nlu.intent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccountOpeningIntentDetectorTest {

    private final AccountOpeningIntentDetector detector = new AccountOpeningIntentDetector();

    @ParameterizedTest
    @ValueSource(strings = {
            "통장을 개설하고 싶어",
            "통장 개설에 뭐가 필요해?",
            "계좌 만들려면 어떻게 해야 해?",
            "새 통장이 필요해",
            "신규 계좌를 개설하고 싶어요"
    })
    void 통장_계좌_개설_관련_발화를_감지한다(String utterance) {
        assertThat(detector.matches(utterance)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "내 계좌 잔액 알려줘",
            "통장 재발급하고 싶어",
            "딸에게 송금해줘",
            "오늘 날씨가 어때?"
    })
    void 무관한_발화는_감지하지_않는다(String utterance) {
        assertThat(detector.matches(utterance)).isFalse();
    }
}

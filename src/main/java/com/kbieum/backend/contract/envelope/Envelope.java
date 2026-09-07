package com.kbieum.backend.contract.envelope;

/**
 * 대화 응답 (Conversation Envelope). {@code ieum-spec/shared/03-api-contract.md} 4절과 1:1.
 *
 * <p>대화 턴, action 완료 결과, 예약 확정/취소, 자동이체 해지가 전부 이 형태로 나간다.
 * 같은 엔드포인트가 상황에 따라 형태를 바꾸지 않는다.
 */
public record Envelope(

        /**
         * TTS·말풍선 공용. <b>항상 non-null이고 빈 문자열이 아니다.</b>
         * 화면만 바뀌고 할 말이 없어도 실제 문구를 담는다 —
         * 음성이 기본인 서비스에서 침묵은 고장으로 읽힌다.
         */
        String message,

        /** {@code /api/v1/media/tts/{id}.mp3}. <b>nullable</b> — TTS 실패 시 null이고 대화는 계속된다. */
        String audioUrl,

        /** nullable — 더 진행할 것이 없으면(업무 완료 또는 잡담) null. */
        NextDirective next,

        /** nullable — 업무 진행 중일 때만. */
        TurnContext context
) {

    /** 잡담·통지처럼 돌려줄 것이 없는 응답. */
    public static Envelope of(String message) {
        return new Envelope(message, null, null, null);
    }

    public static Envelope of(String message, NextDirective next) {
        return new Envelope(message, null, next, null);
    }
}

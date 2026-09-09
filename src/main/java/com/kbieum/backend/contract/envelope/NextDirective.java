package com.kbieum.backend.contract.envelope;

import com.fasterxml.jackson.annotation.JsonValue;
import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.value.StateId;

import java.util.Map;

/**
 * 대화 응답의 {@code next} — "다음에 무엇을 해야 하는가".
 *
 * <p>★ <b>{@code kind}는 둘뿐이다 — 돌려줄 것이 있느냐 없느냐.</b>
 * <ul>
 *   <li>{@code ACTION} — 앱에서 후속 흐름을 연다. 일반 업무는 값 채우기·제출을 거쳐 서버로
 *       돌아오고({@code POST /actions/{action_progress_id}/complete}),
 *       {@link ActionId#START_ACCOUNT_OPENING}은 앱의 통장 개설 흐름만 연다.</li>
 *   <li>{@code STATE} — 보여주고, 선택지가 있으면 고르게 한다. 돌려주는 것이 <b>없다</b>.
 *       {@code id}는 {@link StateId}.</li>
 * </ul>
 *
 * <p>★ <b>화면 ID는 어디에도 나오지 않는다.</b> 서버는 무엇을 해야 하는지를 말하고,
 * 그것을 어느 화면으로 여느냐는 앱이 정한다.
 */
public record NextDirective(

        /** {@code ACTION} | {@code STATE}. JSON은 소문자 {@code "action"}/{@code "state"}. */
        Kind kind,

        /** {@link ActionId#value()} 또는 {@link StateId#value()}. */
        String id,

        /**
         * {@code id}가 스키마를 결정하는 판별합집합이라 타입 하나로 못 묶는다.
         * 각 모듈이 자기 스키마의 빌더를 갖고 {@code Map}으로 내보낸다.
         * 스키마는 {@code ieum-spec/shared/05-next-data-schemas.md}.
         * <p>🔲 Day 0 확정: 타입 안전을 원하면 {@code sealed interface NextData} + 구현체로
         * 갈 수 있다. 지금은 Map으로 둔다.
         */
        Map<String, Object> data
) {

    /** JSON 표현은 소문자다. */
    public enum Kind {
        ACTION, STATE;

        /** 와이어에 나가는 문자열. */
        @JsonValue
        public String value() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /**
     * ★ {@code kind: "action"}의 {@code data}에 실리는 boolean 키.
     *
     * <p>{@code ACTION_MASTER.voice_confirm} 값을 <b>그대로</b> 실어 보낸다.
     * {@code true}면 앱이 그 action의 진입 화면에서 <b>마이크를 연다</b> —
     * 다만 받는 것은 <b>예/아니오뿐</b>이고, 값 수정은 여전히
     * {@code PATCH /actions/{id}/fields}(화면)뿐이다.
     *
     * <p>★ <b>클라이언트 라우트 테이블에 하드코딩하지 않는다</b> — 단일 출처는 레지스트리다.
     * 현재 {@code true}인 것은 {@link ActionId#LIFE_01_SCHEDULE}과
     * {@link ActionId#LIFE_04_SCHEDULE_EDIT} 둘뿐이고, FIN 도메인 action은 전부 {@code false}다.
     */
    public static final String DATA_VOICE_CONFIRM = "voice_confirm";

    public static NextDirective ofAction(ActionId id, Map<String, Object> data) {
        return new NextDirective(Kind.ACTION, id.value(), data);
    }

    public static NextDirective ofState(StateId id, Map<String, Object> data) {
        return new NextDirective(Kind.STATE, id.value(), data);
    }
}

package com.kbieum.backend.contract.envelope;

import java.util.List;

/**
 * 필드 하나. {@code next{kind:"action"}}의 {@code data.fields} 원소 — <b>순서가 계약이다.</b>
 *
 * <p>★ <b>빈 필드도 반드시 포함한다</b>({@code value = null}). 골격이 항상 완전해야
 * 앱이 스키마를 복제하지 않고도 "무엇이 필요한지"를 이 응답만 보고 안다.
 *
 * <p>★ {@code GET /actions/{id}}의 {@code fields}와 <b>완전히 같은 스키마</b>다 —
 * 대화 응답으로 올 때와 직접 조회할 때 형태가 다르면 앱이 두 가지를 다루게 된다.
 */
public record FieldView(

        /** ★ 영문 스네이크. 카탈로그의 단일 출처는 ieum-spec/shared/06-actions-and-fields.md 2-1절. */
        String key,

        /** 한국어. 서버가 내려준다 — API 계약에 한글 키가 생기지 않게 하기 위해. */
        String label,

        /**
         * 값의 성격. 화면을 지시하는 것이 아니다.
         * {@code money | ref | account_no | text | date | time | datetime | enum | place | choice | secret}
         * <p>🔲 Day 0 확정: 문자열로 둘지 enum으로 올릴지. 지금은 {@code ACTION_MASTER.field_schema}의
         * JSONB 값을 그대로 통과시키므로 문자열이다.
         */
        String type,

        /** 원값. null이면 미충족. ★ {@code secret}은 <b>항상 null</b>(응답에 담지 않는다). */
        Object value,

        /** 서버가 포맷한 문자열. null 가능. 화면은 이걸 그리고, 갱신 요청에는 {@code value}를 싣는다. */
        String display,

        /** {@code enum}/{@code choice}일 때만. 그 외에는 null. */
        List<String> options,

        /** 필수 여부. ★ 선택 필드는 난이도 계산에도 세지 않는다. */
        boolean required,

        /** {@code voice | touch | text | null} — ★ <b>서버가 판정한다.</b> */
        String filledVia
) {
}

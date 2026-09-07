package com.kbieum.backend.conversation.message;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/**
 * {@code interface_outcome.result} — ieum-spec/shared/02-glossary-and-ids.md 4절의
 * {@code ACTION_PROGRESS.result}와 같은 값 집합. {@link #interfaceOutcome}은 JSONB 안에
 * 들어가므로(엔티티 컬럼 CHECK 제약이 아니다) Jackson으로 직접 소문자 직렬화한다.
 * {@link InterfaceOutcome#result()}가 이 타입을 쓴다.
 */
public enum InterfaceResult {
    SUCCESS,
    FAIL;

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static InterfaceResult fromValue(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}

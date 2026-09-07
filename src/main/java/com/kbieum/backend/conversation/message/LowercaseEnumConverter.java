package com.kbieum.backend.conversation.message;

import jakarta.persistence.AttributeConverter;

import java.util.Locale;

/**
 * 문서(docs/backend/03-database.md 6절)의 DB 값은 전부 소문자 스네이크
 * (예: {@code 'help_request'})인데 자바 enum 관례는 대문자다. {@code enum.name()}과
 * DB 값을 기계적으로 오가는 공통 로직만 여기 둔다 — 각 enum 컨버터는 타입만 지정한다.
 */
abstract class LowercaseEnumConverter<E extends Enum<E>> implements AttributeConverter<E, String> {

    private final Class<E> enumType;

    protected LowercaseEnumConverter(Class<E> enumType) {
        this.enumType = enumType;
    }

    @Override
    public String convertToDatabaseColumn(E attribute) {
        return attribute == null ? null : attribute.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public E convertToEntityAttribute(String dbData) {
        return dbData == null ? null : Enum.valueOf(enumType, dbData.toUpperCase(Locale.ROOT));
    }
}

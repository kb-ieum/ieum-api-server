package com.kbieum.backend.nlu.catalog;

/**
 * {@code ACTION_MASTER.field_schema} 배열 원소 하나 — docs/backend/03-database.md 3절
 * {@code [{key, label, type, required, persist}]}과 1:1.
 *
 * <p>{@code persist}는 여기 담지 않는다 — 지금 시드에 {@code secret} 타입 필드가 없어
 * 항상 기본값(저장함)이면 충분하다({@code channel.progress.JdbcTaskProgressAdapter}의
 * {@code COALESCE(..., TRUE)}와 같은 전제).
 */
public record ActionFieldSpec(String key, String label, String type, boolean required) {
}

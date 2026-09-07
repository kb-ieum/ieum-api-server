package com.kbieum.backend.nlu.catalog;

import java.util.ArrayList;
import java.util.List;

/**
 * {@link ActionCatalogEntry} 목록을 시스템 프롬프트에 넣을 고정 형식 텍스트로 렌더링한다.
 * docs/backend/04-conversation-pipeline.md 3-2절의 예시 형식 그대로다:
 * <pre>
 * [FIN]  FIN_04_TRANSFER  송금  필드: recipient, amount
 * [LIFE] LIFE_01_SCHEDULE 생활 일정 등록  필드: title, date, (time)
 * </pre>
 * {@code (괄호)}는 선택 필드({@code required: false}).
 */
public final class ActionCatalogRenderer {

    private ActionCatalogRenderer() {
    }

    public static String render(List<ActionCatalogEntry> entries) {
        StringBuilder text = new StringBuilder();
        for (ActionCatalogEntry entry : entries) {
            text.append('[').append(entry.domain()).append("] ")
                    .append(entry.actionId()).append("  ")
                    .append(entry.label());
            String fields = renderFields(entry);
            if (!fields.isEmpty()) {
                text.append("  필드: ").append(fields);
            }
            text.append('\n');
        }
        return text.toString().stripTrailing();
    }

    private static String renderFields(ActionCatalogEntry entry) {
        List<String> parts = new ArrayList<>(entry.requiredFieldKeys());
        for (String optionalKey : entry.optionalFieldKeys()) {
            parts.add("(" + optionalKey + ")");
        }
        return String.join(", ", parts);
    }
}

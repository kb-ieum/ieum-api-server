package com.kbieum.backend.nlu.catalog;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * docs/backend/04-conversation-pipeline.md 3-2절의 렌더링 예시 형식을 그대로 만드는지 검증한다.
 */
class ActionCatalogRendererTest {

    @Test
    void 도메인_태그와_필드_목록을_문서_예시_형식으로_렌더링한다() {
        List<ActionCatalogEntry> entries = List.of(
                new ActionCatalogEntry("FR-S-FIN-04", "FIN_04_TRANSFER", "FIN", "송금",
                        List.of("recipient", "amount"), List.of()),
                new ActionCatalogEntry("FR-S-LIFE-01", "LIFE_01_SCHEDULE", "LIFE", "생활 일정 등록",
                        List.of("title", "date"), List.of("time", "place")));

        String rendered = ActionCatalogRenderer.render(entries);

        assertThat(rendered).isEqualTo(
                "[FIN] FIN_04_TRANSFER  송금  필드: recipient, amount\n"
                        + "[LIFE] LIFE_01_SCHEDULE  생활 일정 등록  필드: title, date, (time), (place)");
    }

    @Test
    void 필드가_없으면_필드_구간을_아예_붙이지_않는다() {
        List<ActionCatalogEntry> entries = List.of(
                new ActionCatalogEntry("FR-S-FIN-11", "FIN_11_FAVORITE", "FIN", "즐겨찾기 등록",
                        List.of(), List.of()));

        String rendered = ActionCatalogRenderer.render(entries);

        assertThat(rendered).isEqualTo("[FIN] FIN_11_FAVORITE  즐겨찾기 등록");
    }
}

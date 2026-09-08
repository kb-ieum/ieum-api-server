package com.kbieum.backend.nlu.catalog;

import com.kbieum.backend.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 완료 조건: "action 카탈로그가 ACTION_MASTER 조인 쿼리로 자동 생성됨". V101/V201 실제 시드로
 * 검증한다.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ActionCatalogRepositoryTest {

    @Autowired
    private ActionCatalogRepository repository;

    @Test
    void task_type당_한_행만_들어간다() {
        List<ActionCatalogEntry> catalog = repository.findEntryActionCatalog();

        // 시드된 16개 task_type(FIN 14 + LIFE 2) 그대로 — 모든 업무가 1단계다
        // (FR-S-FIN-07도 2026-09-08부터, kb-algorithm-study/ieum-spec#2).
        assertThat(catalog).hasSize(16);
        assertThat(catalog).extracting(ActionCatalogEntry::taskTypeId).doesNotHaveDuplicates();
        assertThat(catalog).extracting(ActionCatalogEntry::actionId).doesNotHaveDuplicates();
    }

    @Test
    void 송금_항목이_필요_필드와_도메인을_field_schema대로_담는다() {
        List<ActionCatalogEntry> catalog = repository.findEntryActionCatalog();

        ActionCatalogEntry transfer = catalog.stream()
                .filter(entry -> "FR-S-FIN-04".equals(entry.taskTypeId()))
                .findFirst()
                .orElseThrow();

        assertThat(transfer.actionId()).isEqualTo("FIN_04_TRANSFER");
        assertThat(transfer.domain()).isEqualTo("FIN");
        assertThat(transfer.requiredFieldKeys()).contains("amount");
    }

    @Test
    void 통장_재발급은_1단계_action만_카탈로그에_들어간다() {
        List<ActionCatalogEntry> catalog = repository.findEntryActionCatalog();

        ActionCatalogEntry reissue = catalog.stream()
                .filter(entry -> "FR-S-FIN-07".equals(entry.taskTypeId()))
                .findFirst()
                .orElseThrow();

        assertThat(reissue.actionId()).isEqualTo("FIN_07_REISSUE_APPLY");
    }
}

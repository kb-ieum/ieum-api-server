package com.kbieum.backend.nlu.catalog;

import java.util.List;

/** {@code ACTION_MASTER} 행 하나 — {@code GET/PATCH /actions/{id}...}(이슈 #30)가 쓰는 형태. */
public record ActionMasterView(String label, List<ActionFieldSpec> fields) {
}

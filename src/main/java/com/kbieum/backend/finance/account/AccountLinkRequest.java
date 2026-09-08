package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record AccountLinkRequest(
        String ticket,
        @JsonProperty("external_account_ids") List<String> externalAccountIds,
        Consents consents
) {
    public record Consents(boolean inquiry, boolean transfer) {
    }
}

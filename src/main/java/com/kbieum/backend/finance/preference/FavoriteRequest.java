package com.kbieum.backend.finance.preference;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FavoriteRequest(
        String alias,
        @JsonProperty("bank_code") String bankCode,
        @JsonProperty("account_number") String accountNumber
) {
}

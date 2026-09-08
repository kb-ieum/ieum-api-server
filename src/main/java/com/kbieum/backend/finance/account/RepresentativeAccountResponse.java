package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RepresentativeAccountResponse(
        @JsonProperty("account_id") String accountId,
        @JsonProperty("is_representative") boolean representative
) {
}

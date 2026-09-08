package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RepresentativeAccountRequest(@JsonProperty("account_id") String accountId) {
}

package com.kbieum.backend.finance.account;

import java.util.List;

public record ConsentsResponse(List<ConsentResponse> consents) {
    public static ConsentsResponse from(List<AccountConsent> consents) {
        return new ConsentsResponse(consents.stream().map(ConsentResponse::from).toList());
    }
}

package com.kbieum.backend.finance.adapter;

import java.math.BigDecimal;

public record LinkableAccount(
        String externalAccountId,
        String bankName,
        String accountNumberMasked,
        String accountType,
        BigDecimal balance
) {
}

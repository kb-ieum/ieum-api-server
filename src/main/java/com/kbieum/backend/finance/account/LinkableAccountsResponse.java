package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.finance.adapter.LinkableAccount;
import java.util.List;

public record LinkableAccountsResponse(List<Item> accounts) {
    public static LinkableAccountsResponse from(List<LinkableAccount> accounts) {
        return new LinkableAccountsResponse(accounts.stream().map(Item::from).toList());
    }

    public record Item(
            @JsonProperty("external_account_id") String externalAccountId,
            @JsonProperty("bank_name") String bankName,
            @JsonProperty("account_number_masked") String accountNumberMasked,
            @JsonProperty("account_type") String accountType
    ) {
        static Item from(LinkableAccount account) {
            return new Item(account.externalAccountId(), account.bankName(),
                    account.accountNumberMasked(), account.accountType());
        }
    }
}

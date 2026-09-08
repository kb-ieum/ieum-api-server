package com.kbieum.backend.finance.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public record AccountLinkResponse(List<AccountItem> accounts, List<ConsentResponse> consents) {
    public static AccountLinkResponse from(List<Account> accounts, List<AccountConsent> consents) {
        return new AccountLinkResponse(accounts.stream().map(AccountItem::from).toList(),
                consents.stream().map(ConsentResponse::from).toList());
    }

    public record AccountItem(
            @JsonProperty("account_id") String accountId,
            @JsonProperty("bank_name") String bankName,
            @JsonProperty("account_number_masked") String accountNumberMasked,
            BigDecimal balance,
            @JsonProperty("balance_display") String balanceDisplay,
            @JsonProperty("is_representative") boolean representative
    ) {
        static AccountItem from(Account account) {
            return new AccountItem(account.getAccountId(), account.getBankName(),
                    account.getAccountNumberMasked(), account.getBalance(),
                    NumberFormat.getIntegerInstance(Locale.KOREA).format(account.getBalance()) + "원",
                    account.isRepresentative());
        }
    }
}

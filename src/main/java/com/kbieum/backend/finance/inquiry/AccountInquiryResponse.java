package com.kbieum.backend.finance.inquiry;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.finance.account.Account;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public record AccountInquiryResponse(List<AccountItem> accounts) {
    public static AccountInquiryResponse from(List<Account> accounts, boolean transferEnabled) {
        return new AccountInquiryResponse(accounts.stream()
                .map(account -> AccountItem.from(account, transferEnabled))
                .toList());
    }

    public record AccountItem(
            @JsonProperty("account_id") String accountId,
            @JsonProperty("bank_name") String bankName,
            @JsonProperty("account_number_masked") String accountNumberMasked,
            BigDecimal balance,
            @JsonProperty("balance_display") String balanceDisplay,
            @JsonProperty("is_representative") boolean representative,
            @JsonProperty("transfer_enabled") boolean transferEnabled
    ) {
        private static AccountItem from(Account account, boolean transferEnabled) {
            return new AccountItem(account.getAccountId(), account.getBankName(),
                    account.getAccountNumberMasked(), account.getBalance(),
                    NumberFormat.getIntegerInstance(Locale.KOREA).format(account.getBalance()) + "원",
                    account.isRepresentative(), transferEnabled);
        }
    }
}

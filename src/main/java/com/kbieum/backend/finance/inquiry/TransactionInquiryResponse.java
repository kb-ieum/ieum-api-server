package com.kbieum.backend.finance.inquiry;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import com.kbieum.backend.finance.transfer.TransactionStatus;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public record TransactionInquiryResponse(List<TransactionItem> transactions) {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DATE_DISPLAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    public static TransactionInquiryResponse from(List<FinancialTransaction> transactions) {
        return new TransactionInquiryResponse(transactions.stream().map(TransactionItem::from).toList());
    }

    public record TransactionItem(
            @JsonProperty("transaction_id") String transactionId,
            @JsonProperty("transaction_type") String transactionType,
            BigDecimal amount,
            @JsonProperty("amount_display") String amountDisplay,
            @JsonProperty("counterparty_name") String counterpartyName,
            String memo,
            @JsonProperty("transacted_at") OffsetDateTime transactedAt,
            @JsonProperty("transacted_at_display") String transactedAtDisplay,
            @JsonProperty("balance_after") BigDecimal balanceAfter,
            TransactionStatus status
    ) {
        private static TransactionItem from(FinancialTransaction transaction) {
            OffsetDateTime transactedAt = transaction.getTransactedAt().atZone(SEOUL).toOffsetDateTime();
            String sign = "입금".equals(transaction.getTransactionType()) ? "+ " : "- ";
            String amountDisplay = sign
                    + NumberFormat.getIntegerInstance(Locale.KOREA).format(transaction.getAmount()) + "원";
            return new TransactionItem(transaction.getTransactionId(), transaction.getTransactionType(),
                    transaction.getAmount(), amountDisplay, transaction.getCounterpartyName(), transaction.getMemo(),
                    transactedAt, DATE_DISPLAY.format(transactedAt), transaction.getBalanceAfter(),
                    transaction.getStatus());
        }
    }
}

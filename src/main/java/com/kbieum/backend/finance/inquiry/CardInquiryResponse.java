package com.kbieum.backend.finance.inquiry;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.kbieum.backend.finance.account.Card;
import com.kbieum.backend.finance.account.CardTransaction;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class CardInquiryResponse {
    private CardInquiryResponse() {}

    public record Cards(List<CardItem> cards) {
        public static Cards from(List<FinanceInquiryService.CardInquiryResult> cards) {
            return new Cards(cards.stream().map(CardItem::from).toList());
        }
    }

    public record CardItem(
            @JsonProperty("card_id") String cardId,
            @JsonProperty("card_company") String cardCompany,
            @JsonProperty("card_name") String cardName,
            @JsonProperty("card_number_masked") String cardNumberMasked,
            @JsonProperty("this_month_amount") BigDecimal thisMonthAmount,
            @JsonProperty("this_month_amount_display") String thisMonthAmountDisplay,
            @JsonProperty("payment_due_day") int paymentDueDay
    ) {
        private static CardItem from(FinanceInquiryService.CardInquiryResult result) {
            Card card = result.card();
            return new CardItem(card.getCardId(), card.getCardCompany(), card.getCardName(),
                    card.getCardNumberMasked(), result.thisMonthAmount(),
                    money(result.thisMonthAmount()), card.getPaymentDueDay());
        }
    }

    public record Transactions(List<TransactionItem> transactions) {
        public static Transactions from(List<CardTransaction> transactions) {
            return new Transactions(transactions.stream().map(TransactionItem::from).toList());
        }
    }

    public record TransactionItem(
            @JsonProperty("card_tx_id") String cardTransactionId,
            @JsonProperty("merchant_name") String merchantName,
            BigDecimal amount,
            @JsonProperty("amount_display") String amountDisplay,
            @JsonProperty("approved_at") OffsetDateTime approvedAt,
            @JsonProperty("approved_at_display") String approvedAtDisplay
    ) {
        private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
        private static final DateTimeFormatter DATE_DISPLAY =
                DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

        private static TransactionItem from(CardTransaction transaction) {
            OffsetDateTime approvedAt = transaction.getApprovedAt().atZone(SEOUL).toOffsetDateTime();
            return new TransactionItem(transaction.getCardTransactionId(), transaction.getMerchantName(),
                    transaction.getAmount(), money(transaction.getAmount()), approvedAt,
                    DATE_DISPLAY.format(approvedAt));
        }
    }

    private static String money(BigDecimal amount) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원";
    }
}

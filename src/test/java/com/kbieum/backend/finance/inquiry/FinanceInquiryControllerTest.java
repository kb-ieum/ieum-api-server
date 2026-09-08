package com.kbieum.backend.finance.inquiry;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.Card;
import com.kbieum.backend.finance.account.CardTransaction;
import com.kbieum.backend.finance.account.InsurancePolicy;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import com.kbieum.backend.finance.transfer.TransactionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class FinanceInquiryControllerTest {
    private static final String AUTHORIZATION = "Bearer access";
    private static final String DEVICE = "dev_1";
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final FinanceInquiryService service = mock(FinanceInquiryService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FinanceInquiryController(service)).build();
    private final MockMvc cardMvc = MockMvcBuilders.standaloneSetup(new CardInquiryController(service)).build();
    private final MockMvc insuranceMvc = MockMvcBuilders.standaloneSetup(
            new InsuranceInquiryController(service)).build();

    @Test
    void 계좌목록을_명세형식으로_반환한다() throws Exception {
        Account account = new Account("ac_1", "us_1", "co_i", "국민은행",
                "1234-**-****56", "입출금", new BigDecimal("320000"), true, NOW, NOW);
        when(service.findAccounts(AUTHORIZATION, DEVICE))
                .thenReturn(new FinanceInquiryService.AccountInquiryResult(List.of(account), true));

        mvc.perform(get("/api/v1/accounts")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts[0].account_id").value("ac_1"))
                .andExpect(jsonPath("$.accounts[0].balance").value(320000))
                .andExpect(jsonPath("$.accounts[0].balance_display").value("320,000원"))
                .andExpect(jsonPath("$.accounts[0].is_representative").value(true))
                .andExpect(jsonPath("$.accounts[0].transfer_enabled").value(true));
    }

    @Test
    void 거래내역을_금액과_KST_표시값으로_반환한다() throws Exception {
        FinancialTransaction transaction = mock(FinancialTransaction.class);
        when(transaction.getTransactionId()).thenReturn("tx_1");
        when(transaction.getTransactionType()).thenReturn("입금");
        when(transaction.getAmount()).thenReturn(new BigDecimal("850000"));
        when(transaction.getCounterpartyName()).thenReturn("국민연금공단");
        when(transaction.getTransactedAt()).thenReturn(Instant.parse("2026-09-03T00:12:00Z"));
        when(transaction.getBalanceAfter()).thenReturn(new BigDecimal("320000"));
        when(transaction.getStatus()).thenReturn(TransactionStatus.completed);
        when(service.findTransactions(AUTHORIZATION, DEVICE, "ac_1", "2026-09-01", "2026-09-08"))
                .thenReturn(List.of(transaction));

        mvc.perform(get("/api/v1/accounts/ac_1/transactions")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE)
                        .queryParam("from", "2026-09-01").queryParam("to", "2026-09-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions[0].transaction_id").value("tx_1"))
                .andExpect(jsonPath("$.transactions[0].amount_display").value("+ 850,000원"))
                .andExpect(jsonPath("$.transactions[0].transacted_at").value("2026-09-03T09:12:00+09:00"))
                .andExpect(jsonPath("$.transactions[0].transacted_at_display").value("9월 3일"))
                .andExpect(jsonPath("$.transactions[0].status").value("completed"));
    }

    @Test
    void 게이트실패는_REAUTH_REQUIRED를_반환한다() throws Exception {
        when(service.findAccounts(AUTHORIZATION, DEVICE))
                .thenThrow(new ApiException(ErrorCode.REAUTH_REQUIRED, "최근 본인인증이 필요합니다"));

        mvc.perform(get("/api/v1/accounts")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REAUTH_REQUIRED"));
    }

    @Test
    void 카드목록을_월사용액_표시값과_함께_반환한다() throws Exception {
        Card card = mock(Card.class);
        when(card.getCardId()).thenReturn("cd_1");
        when(card.getCardCompany()).thenReturn("KB국민카드");
        when(card.getCardName()).thenReturn("굿데이 카드");
        when(card.getCardNumberMasked()).thenReturn("1234-**-****-5678");
        when(card.getPaymentDueDay()).thenReturn(14);
        when(service.findCards(AUTHORIZATION, DEVICE)).thenReturn(List.of(
                new FinanceInquiryService.CardInquiryResult(card, new BigDecimal("284300"))));

        cardMvc.perform(get("/api/v1/cards")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cards[0].card_id").value("cd_1"))
                .andExpect(jsonPath("$.cards[0].card_company").value("KB국민카드"))
                .andExpect(jsonPath("$.cards[0].this_month_amount").value(284300))
                .andExpect(jsonPath("$.cards[0].this_month_amount_display").value("284,300원"))
                .andExpect(jsonPath("$.cards[0].payment_due_day").value(14));
    }

    @Test
    void 카드사용내역을_금액과_KST_표시값으로_반환한다() throws Exception {
        CardTransaction transaction = mock(CardTransaction.class);
        when(transaction.getCardTransactionId()).thenReturn("ct_1");
        when(transaction.getMerchantName()).thenReturn("○○마트");
        when(transaction.getAmount()).thenReturn(new BigDecimal("32400"));
        when(transaction.getApprovedAt()).thenReturn(Instant.parse("2026-09-05T02:20:00Z"));
        when(service.findCardTransactions(AUTHORIZATION, DEVICE, "cd_1"))
                .thenReturn(List.of(transaction));

        cardMvc.perform(get("/api/v1/cards/cd_1/transactions")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions[0].card_tx_id").value("ct_1"))
                .andExpect(jsonPath("$.transactions[0].amount_display").value("32,400원"))
                .andExpect(jsonPath("$.transactions[0].approved_at")
                        .value("2026-09-05T11:20:00+09:00"))
                .andExpect(jsonPath("$.transactions[0].approved_at_display").value("9월 5일"));
    }

    @Test
    void 보험목록을_명세형식으로_반환한다() throws Exception {
        InsurancePolicy policy = mock(InsurancePolicy.class);
        when(policy.getPolicyId()).thenReturn("ip_1");
        when(policy.getInsurerName()).thenReturn("KB손해보험");
        when(policy.getProductName()).thenReturn("실손의료비보험");
        when(policy.getPremiumAmount()).thenReturn(new BigDecimal("42000"));
        when(policy.getPaymentStatus()).thenReturn("정상납입");
        when(policy.getNextPaymentDate()).thenReturn(LocalDate.parse("2026-09-25"));
        when(service.findInsurances(AUTHORIZATION, DEVICE)).thenReturn(List.of(policy));

        insuranceMvc.perform(get("/api/v1/insurances")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policies[0].policy_id").value("ip_1"))
                .andExpect(jsonPath("$.policies[0].premium_amount_display").value("42,000원"))
                .andExpect(jsonPath("$.policies[0].payment_status").value("정상납입"))
                .andExpect(jsonPath("$.policies[0].next_payment_date").value("2026-09-25"))
                .andExpect(jsonPath("$.policies[0].next_payment_date_display").value("9월 25일"));
    }
}

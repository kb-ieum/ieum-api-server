package com.kbieum.backend.finance.inquiry;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.transfer.FinancialTransaction;
import com.kbieum.backend.finance.transfer.TransactionStatus;
import java.math.BigDecimal;
import java.time.Instant;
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
}

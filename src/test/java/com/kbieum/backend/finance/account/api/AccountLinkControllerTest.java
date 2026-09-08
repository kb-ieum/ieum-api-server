package com.kbieum.backend.finance.account.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.AccountConsent;
import com.kbieum.backend.finance.account.AccountLinkRequest;
import com.kbieum.backend.finance.account.AccountLinkService;
import com.kbieum.backend.finance.account.ConsentStatus;
import com.kbieum.backend.finance.account.ConsentType;
import com.kbieum.backend.finance.account.TransferConsentRequest;
import com.kbieum.backend.finance.adapter.LinkableAccount;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AccountLinkControllerTest {
    private static final String AUTHORIZATION = "Bearer access";
    private static final String DEVICE = "dev_1";
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final AccountLinkService service = mock(AccountLinkService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AccountLinkController(service)).build();

    @Test
    void 연동가능_계좌를_명세_형식으로_반환한다() throws Exception {
        when(service.findLinkable(AUTHORIZATION, DEVICE)).thenReturn(List.of(
                new LinkableAccount("ob_acc_1", "국민은행", "1234-**-****56", "입출금",
                        new BigDecimal("320000"))));

        mvc.perform(get("/api/v1/accounts/linkable")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts[0].external_account_id").value("ob_acc_1"))
                .andExpect(jsonPath("$.accounts[0].bank_name").value("국민은행"))
                .andExpect(jsonPath("$.accounts[0].account_number_masked").value("1234-**-****56"));
    }

    @Test
    void 계좌연동은_계좌와_동의를_함께_반환한다() throws Exception {
        Account account = new Account("ac_1", "us_1", "co_inquiry", "국민은행",
                "1234-**-****56", "입출금", new BigDecimal("320000"), true, NOW, NOW);
        AccountConsent inquiry = new AccountConsent("co_inquiry", "us_1", ConsentType.inquiry,
                NOW, null, ConsentStatus.active);
        AccountConsent transfer = new AccountConsent("co_transfer", "us_1", ConsentType.transfer,
                NOW, Instant.parse("2027-09-08T00:00:00Z"), ConsentStatus.active);
        when(service.link(AUTHORIZATION, DEVICE, new AccountLinkRequest("tk_1", List.of("ob_acc_1"),
                new AccountLinkRequest.Consents(true, true))))
                .thenReturn(new AccountLinkService.AccountLinkResult(
                        List.of(account), List.of(inquiry, transfer)));

        mvc.perform(post("/api/v1/accounts/link")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ticket":"tk_1","external_account_ids":["ob_acc_1"],
                                 "consents":{"inquiry":true,"transfer":true}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts[0].account_id").value("ac_1"))
                .andExpect(jsonPath("$.accounts[0].balance").value(320000))
                .andExpect(jsonPath("$.accounts[0].balance_display").value("320,000원"))
                .andExpect(jsonPath("$.accounts[0].is_representative").value(true))
                .andExpect(jsonPath("$.consents[0].expires_at").doesNotExist())
                .andExpect(jsonPath("$.consents[1].consent_type").value("transfer"));
    }

    @Test
    void 동의목록과_출금이체_재동의를_반환한다() throws Exception {
        AccountConsent inquiry = new AccountConsent("co_i", "us_1", ConsentType.inquiry,
                NOW, null, ConsentStatus.active);
        AccountConsent transfer = new AccountConsent("co_t", "us_1", ConsentType.transfer,
                NOW, Instant.parse("2027-09-08T00:00:00Z"), ConsentStatus.active);
        when(service.findConsents(AUTHORIZATION, DEVICE)).thenReturn(List.of(inquiry, transfer));
        when(service.renewTransferConsent(AUTHORIZATION, DEVICE, new TransferConsentRequest("tk_1")))
                .thenReturn(transfer);

        mvc.perform(get("/api/v1/accounts/consents")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consents.length()").value(2));
        mvc.perform(post("/api/v1/accounts/consents/transfer")
                        .header("Authorization", AUTHORIZATION).header("X-Device-Id", DEVICE)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ticket\":\"tk_1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consent_type").value("transfer"))
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.expires_at").exists());
    }

    @Test
    void 검증실패는_공통_에러형식으로_반환한다() throws Exception {
        when(service.findLinkable(null, DEVICE))
                .thenThrow(new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다"));

        mvc.perform(get("/api/v1/accounts/linkable").header("X-Device-Id", DEVICE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("SESSION_EXPIRED"));
    }
}

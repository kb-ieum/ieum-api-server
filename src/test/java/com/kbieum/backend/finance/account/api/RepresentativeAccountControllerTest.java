package com.kbieum.backend.finance.account.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kbieum.backend.finance.account.Account;
import com.kbieum.backend.finance.account.RepresentativeAccountRequest;
import com.kbieum.backend.finance.account.RepresentativeAccountService;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class RepresentativeAccountControllerTest {
    private final RepresentativeAccountService service = mock(RepresentativeAccountService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new RepresentativeAccountController(service)).build();

    @Test
    void 대표계좌를_변경한다() throws Exception {
        Account selected = new Account("ac_2", "us_1", null, "국민은행", "masked", "입출금",
                new BigDecimal("100000"), true, Instant.EPOCH, Instant.EPOCH);
        when(service.change("Bearer access", "dev_1", new RepresentativeAccountRequest("ac_2")))
                .thenReturn(selected);

        mvc.perform(put("/api/v1/accounts/representative")
                        .header("Authorization", "Bearer access").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"account_id\":\"ac_2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account_id").value("ac_2"))
                .andExpect(jsonPath("$.is_representative").value(true));
    }
}

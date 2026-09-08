package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PinControllerTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final PinService service = mock(PinService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new PinController(service)).build();

    @Test
    void PIN을_등록하면_해시를_노출하지_않고_201을_반환한다() throws Exception {
        when(service.register("Bearer access", "dev_1", new PinRequest("1234")))
                .thenReturn(AuthCredential.pin("cr_1", "us_1", "dev_1", "bcrypt-hash", NOW));
        mvc.perform(post("/api/v1/auth/credentials/pin")
                        .header("Authorization", "Bearer access").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"1234\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.credential_id").value("cr_1"))
                .andExpect(jsonPath("$.credential_type").value("PIN"))
                .andExpect(jsonPath("$.created_at").exists())
                .andExpect(jsonPath("$.credential_key").doesNotExist());
    }

    @Test
    void PIN_로그인은_공통_세션_응답을_반환한다() throws Exception {
        when(service.login("dev_1", new PinRequest("1234"))).thenReturn(
                new LoginResult(new AuthSessionService.IssuedSession(
                        "access", "refresh", Duration.ofMinutes(30)), true));
        mvc.perform(post("/api/v1/auth/login/pin").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").value("access"))
                .andExpect(jsonPath("$.refresh_token").value("refresh"))
                .andExpect(jsonPath("$.access_expires_in").value(1800))
                .andExpect(jsonPath("$.account_linked").value(true));
    }

    @Test
    void PIN_불일치는_공통_401_AUTH_FAILED다() throws Exception {
        when(service.login("dev_1", new PinRequest("9999")))
                .thenThrow(new ApiException(ErrorCode.AUTH_FAILED, "PIN이 일치하지 않습니다"));
        mvc.perform(post("/api/v1/auth/login/pin").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pin\":\"9999\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_FAILED"));
    }
}

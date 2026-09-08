package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SmsLoginControllerTest {
    private final SmsLoginService service = mock(SmsLoginService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SmsLoginController(service)).build();

    @Test
    void 로그인_요청과_응답이_API_계약을_따른다() throws Exception {
        when(service.login("dev_1", new SmsLoginRequest("tk_login"))).thenReturn(
                new LoginResult(new AuthSessionService.IssuedSession(
                        "access", "refresh", Duration.ofMinutes(30)), true));
        mvc.perform(post("/api/v1/auth/login/sms").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ticket\":\"tk_login\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").value("access"))
                .andExpect(jsonPath("$.refresh_token").value("refresh"))
                .andExpect(jsonPath("$.access_expires_in").value(1800))
                .andExpect(jsonPath("$.next_step").value("PIN_SETUP"))
                .andExpect(jsonPath("$.account_linked").value(true));
        verify(service).login("dev_1", new SmsLoginRequest("tk_login"));
    }

    @Test
    void 인증_실패는_공통_401_응답이다() throws Exception {
        when(service.login("dev_1", new SmsLoginRequest("invalid")))
                .thenThrow(new ApiException(ErrorCode.AUTH_FAILED, "유효하지 않은 인증 ticket입니다"));
        mvc.perform(post("/api/v1/auth/login/sms").header("X-Device-Id", "dev_1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ticket\":\"invalid\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_FAILED"))
                .andExpect(jsonPath("$.error.detail").isMap());
    }

    @Test
    void 누락된_헤더와_본문도_공통_에러로_응답한다() throws Exception {
        when(service.login(null, null))
                .thenThrow(new ApiException(ErrorCode.VALIDATION_ERROR, "필수값이 없습니다"));
        mvc.perform(post("/api/v1/auth/login/sms"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void 잘못된_JSON도_공통_에러로_응답한다() throws Exception {
        mvc.perform(post("/api/v1/auth/login/sms").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(service);
    }
}

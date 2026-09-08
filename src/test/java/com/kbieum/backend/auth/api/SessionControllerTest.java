package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.session.AuthSessionService;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SessionControllerTest {
    private final AuthSessionService service = mock(AuthSessionService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SessionController(service)).build();

    @Test
    void refresh는_새_토큰_응답을_반환한다() throws Exception {
        when(service.refresh("old-refresh")).thenReturn(
                new AuthSessionService.IssuedSession("new-access", "new-refresh", Duration.ofMinutes(30)));
        mvc.perform(post("/api/v1/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"old-refresh\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").value("new-access"))
                .andExpect(jsonPath("$.refresh_token").value("new-refresh"))
                .andExpect(jsonPath("$.access_expires_in").value(1800));
    }

    @Test
    void 로그아웃은_Bearer_token과_기기를_전달하고_204를_반환한다() throws Exception {
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer access")
                        .header("X-Device-Id", "dev_1"))
                .andExpect(status().isNoContent());
        verify(service).logout("access", "dev_1");
    }
}

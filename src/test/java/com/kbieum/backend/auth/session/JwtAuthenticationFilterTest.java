package com.kbieum.backend.auth.session;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private final AuthSessionService sessionService = mock(AuthSessionService.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
            sessionService, new AuthAuthenticationEntryPoint());

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void Bearer_토큰이_유효하면_SecurityContext에_사용자와_기기를_넣는다()
            throws ServletException, IOException {
        when(sessionService.authenticate("access-token", "dev_1"))
                .thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/reservations");
        request.addHeader("Authorization", "Bearer access-token");
        request.addHeader("X-Device-Id", "dev_1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        assertThat(principal).isEqualTo(new AuthenticatedUser("us_1", "dev_1"));
        verify(sessionService).authenticate("access-token", "dev_1");
    }

    @Test
    void 인증_실패는_공통_에러_JSON으로_응답한다() throws ServletException, IOException {
        when(sessionService.authenticate("expired-token", "dev_1"))
                .thenThrow(new ApiException(ErrorCode.TOKEN_EXPIRED, "Access Token이 만료됐습니다"));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/reservations");
        request.addHeader("Authorization", "Bearer expired-token");
        request.addHeader("X-Device-Id", "dev_1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("\"code\":\"TOKEN_EXPIRED\"");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}

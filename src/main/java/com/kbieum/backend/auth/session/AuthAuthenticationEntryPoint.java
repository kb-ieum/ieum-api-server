package com.kbieum.backend.auth.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kbieum.backend.contract.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/** Spring Security의 401을 애플리케이션 공통 에러 JSON으로 변환한다. */
@Component
public class AuthAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException {
        boolean missingDevice = request.getHeader("X-Device-Id") == null
                || request.getHeader("X-Device-Id").isBlank();
        ErrorCode code = exception instanceof AuthAuthenticationException authException
                ? authException.errorCode()
                : missingDevice ? ErrorCode.DEVICE_NOT_REGISTERED : ErrorCode.SESSION_EXPIRED;
        String message = exception instanceof AuthAuthenticationException
                ? exception.getMessage()
                : missingDevice ? "X-Device-Id가 필요합니다" : "로그인이 필요합니다";

        response.setStatus(code.httpStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), Map.of("error", Map.of(
                "code", code.name(),
                "message", message,
                "detail", Map.of()
        )));
    }
}

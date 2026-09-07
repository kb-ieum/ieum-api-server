package com.kbieum.backend.auth.session;

import com.kbieum.backend.contract.error.ErrorCode;
import org.springframework.security.core.AuthenticationException;

/** Spring Security 경계까지 기존 ErrorCode를 보존하는 인증 예외. */
public class AuthAuthenticationException extends AuthenticationException {

    private final ErrorCode errorCode;

    public AuthAuthenticationException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}

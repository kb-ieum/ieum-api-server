package com.kbieum.backend.auth.session;

import java.security.Principal;

/** 인증된 요청에서 사용자와 기기를 함께 전달하는 Security principal. */
public record AuthenticatedUser(String userId, String deviceId) implements Principal {

    @Override
    public String getName() {
        return userId;
    }
}

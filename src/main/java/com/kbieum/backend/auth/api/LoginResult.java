package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.session.AuthSessionService;

public record LoginResult(AuthSessionService.IssuedSession session, boolean accountLinked) {
}

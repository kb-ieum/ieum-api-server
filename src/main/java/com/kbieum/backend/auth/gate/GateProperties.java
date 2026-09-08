package com.kbieum.backend.auth.gate;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.gate")
public record GateProperties(long sensitiveAuthSec) {
}

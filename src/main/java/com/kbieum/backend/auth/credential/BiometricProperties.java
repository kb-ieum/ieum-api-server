package com.kbieum.backend.auth.credential;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.auth")
public record BiometricProperties(Duration biometricChallengeTtl) {
}

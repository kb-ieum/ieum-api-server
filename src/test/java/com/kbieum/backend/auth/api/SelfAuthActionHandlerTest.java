package com.kbieum.backend.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;
import com.kbieum.backend.auth.credential.BiometricProperties;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.contract.action.ActionOutcome;
import com.kbieum.backend.contract.action.ActionRequest;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.value.ActionProgressId;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class SelfAuthActionHandlerTest {
    private static final Instant NOW = Instant.parse("2026-09-08T06:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AuthCredentialRepository credentials = mock(AuthCredentialRepository.class);
    private final BiometricChallengeStore challenges = new BiometricChallengeStore(
            new BiometricProperties(Duration.ofSeconds(60)), clock);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SelfAuthActionHandler handler = new SelfAuthActionHandler(
            credentials, challenges, encoder, clock);

    @BeforeEach
    void pin() {
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(AuthCredential.pin(
                        "cr_pin", "us_1", "dev_1", encoder.encode("1234"), NOW)));
    }

    @Test
    void PIN_SELF_AUTH를_검증한다() {
        ActionOutcome result = handler.complete(request(Map.of("method", "PIN", "secret", "1234")));
        assertThat(result.status()).isEqualTo(ActionOutcome.Status.COMPLETED);
    }

    @Test
    void PIN_형식과_불일치는_AUTH_FAILED다() {
        assertFailed(request(Map.of("method", "PIN", "secret", "12")));
        assertFailed(request(Map.of("method", "PIN", "secret", "9999")));
    }

    @Test
    void 생체_SELF_AUTH는_action에_귀속되고_한번만_사용된다() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = generator.generateKeyPair();
        String publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
        when(credentials.findByUserIdAndDeviceIdAndCredentialType(
                "us_1", "dev_1", CredentialType.BIOMETRIC)).thenReturn(Optional.of(
                AuthCredential.biometric("cr_bio", "us_1", "dev_1", publicKey, NOW)));
        var issued = challenges.issue("us_1", "dev_1", BiometricChallengePurpose.SELF_AUTH, "ap_1");
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(Base64.getUrlDecoder().decode(issued.challenge()));
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
        ActionRequest request = request(Map.of("method", "BIOMETRIC", "challenge_id",
                issued.challengeId(), "signature", signature));

        assertThat(handler.complete(request).status()).isEqualTo(ActionOutcome.Status.COMPLETED);
        assertFailed(request);
    }

    @Test
    void 다른_action의_challenge를_거부하고_소비한다() {
        var issued = challenges.issue("us_1", "dev_1", BiometricChallengePurpose.SELF_AUTH, "ap_other");
        ActionRequest request = request(Map.of("method", "BIOMETRIC", "challenge_id",
                issued.challengeId(), "signature", "bad"));
        assertFailed(request);
        assertThat(challenges.consume(issued.challengeId())).isEmpty();
    }

    private static ActionRequest request(Map<String, Object> transientFields) {
        return new ActionRequest("us_1", "dev_1", "cs_1", new ActionProgressId("ap_1"),
                "ti_1", new com.kbieum.backend.contract.value.ProgressId("pg_1"),
                Map.of(), transientFields);
    }

    private void assertFailed(ActionRequest request) {
        assertThatThrownBy(() -> handler.complete(request))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }
}

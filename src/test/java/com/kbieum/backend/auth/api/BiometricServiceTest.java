package com.kbieum.backend.auth.api;

import com.kbieum.backend.auth.credential.*;
import com.kbieum.backend.auth.device.*;
import com.kbieum.backend.auth.session.*;
import com.kbieum.backend.contract.error.*;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class BiometricServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AuthCredentialRepository credentials = mock(AuthCredentialRepository.class);
    private final DeviceRepository devices = mock(DeviceRepository.class);
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final BiometricChallengeStore challenges = new BiometricChallengeStore(
            new BiometricProperties(Duration.ofSeconds(60)), clock);
    private final BiometricService service = new BiometricService(credentials, devices, sessions, challenges, clock);
    private KeyPair pair;
    private AuthCredential credential;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        pair = generator.generateKeyPair();
        String publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
        credential = AuthCredential.biometric("cr_bio", "us_1", "dev_1", publicKey, NOW);
    }

    @Test
    void 공개키를_등록하고_기존_키는_교체한다() throws Exception {
        when(sessions.authenticate("access", "dev_1")).thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(credentials.save(any())).thenAnswer(i -> i.getArgument(0));
        String key = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
        AuthCredential created = service.register("Bearer access", "dev_1", new BiometricRegisterRequest(key, "ES256"));
        assertThat(created.getCredentialId()).startsWith("cr_");
        assertThat(created.getCredentialKey()).isEqualTo(key);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        String replacement = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));
        assertThat(service.register("Bearer access", "dev_1", new BiometricRegisterRequest(replacement, "ES256")))
                .isSameAs(credential);
        assertThat(credential.getCredentialKey()).isEqualTo(replacement);
    }

    @Test
    void challenge에_올바르게_서명하면_세션을_발급하고_재사용은_거부한다() throws Exception {
        prepareCredential();
        BiometricChallengeStore.IssuedChallenge issued = service.issueChallenge(
                null, "dev_1", BiometricChallengePurpose.LOGIN);
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(Base64.getUrlDecoder().decode(issued.challenge()));
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
        var session = new AuthSessionService.IssuedSession("access", "refresh", Duration.ofMinutes(30));
        when(sessions.issue("us_1", "dev_1")).thenReturn(session);
        assertThat(service.login("dev_1", new BiometricLoginRequest(issued.challengeId(), signature))).isEqualTo(session);
        assertThat(credential.getLastUsedAt()).isEqualTo(NOW);
        assertAuthFailed(() -> service.login("dev_1", new BiometricLoginRequest(issued.challengeId(), signature)));
    }

    @Test
    void 잘못된_서명도_challenge를_소비한다() {
        prepareCredential();
        String challengeId = service.issueChallenge(null, "dev_1", BiometricChallengePurpose.LOGIN).challengeId();
        assertAuthFailed(() -> service.login("dev_1", new BiometricLoginRequest(challengeId, "bad")));
        assertAuthFailed(() -> service.login("dev_1", new BiometricLoginRequest(challengeId, "bad")));
        verifyNoInteractions(sessions);
    }

    @Test
    void self_auth_challenge는_action_progress에_귀속된다() {
        when(sessions.authenticate("access", "dev_1"))
                .thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(devices.findByDeviceIdAndUserId("dev_1", "us_1"))
                .thenReturn(Optional.of(new Device("dev_1", "us_1", NOW)));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));

        var issued = service.issueChallenge("Bearer access", "dev_1",
                BiometricChallengePurpose.SELF_AUTH, "ap_1");

        assertThat(challenges.consume(issued.challengeId())).get()
                .extracting(BiometricChallengeStore.Entry::actionProgressId)
                .isEqualTo("ap_1");
    }

    @Test
    void self_auth에는_action_progress가_필수이고_다른_목적에는_허용하지_않는다() {
        assertValidationFailed(() -> service.issueChallenge("Bearer access", "dev_1",
                BiometricChallengePurpose.SELF_AUTH, null));
        assertValidationFailed(() -> service.issueChallenge(null, "dev_1",
                BiometricChallengePurpose.LOGIN, "ap_1"));
    }

    @Test
    void 잘못된_알고리즘과_공개키를_거부한다() {
        assertThatThrownBy(() -> service.register("Bearer access", "dev_1",
                new BiometricRegisterRequest("bad", "RS256"))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.register("Bearer access", "dev_1",
                new BiometricRegisterRequest("bad", "ES256"))).isInstanceOf(ApiException.class);
    }

    @Test
    void 등록된_생체_credential을_해제한다() {
        when(sessions.authenticate("access", "dev_1")).thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));
        service.unregister("Bearer access", "dev_1");
        verify(credentials).delete(credential);
    }

    private void prepareCredential() {
        when(devices.findById("dev_1")).thenReturn(Optional.of(new Device("dev_1", "us_1", NOW)));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));
    }
    private static void assertAuthFailed(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.AUTH_FAILED));
    }


    private static void assertValidationFailed(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo(ErrorCode.VALIDATION_ERROR));
    }
}

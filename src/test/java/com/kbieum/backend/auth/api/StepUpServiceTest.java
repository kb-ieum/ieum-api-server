package com.kbieum.backend.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.BiometricChallengePurpose;
import com.kbieum.backend.auth.credential.BiometricChallengeStore;
import com.kbieum.backend.auth.credential.BiometricProperties;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.gate.GateProperties;
import com.kbieum.backend.auth.session.AuthSessionService;
import com.kbieum.backend.auth.session.AuthenticatedUser;
import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class StepUpServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-08T00:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AuthSessionService sessions = mock(AuthSessionService.class);
    private final DeviceRepository devices = mock(DeviceRepository.class);
    private final AuthCredentialRepository credentials = mock(AuthCredentialRepository.class);
    private final BiometricChallengeStore challenges = new BiometricChallengeStore(
            new BiometricProperties(Duration.ofSeconds(60)), clock);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final StepUpService service = new StepUpService(sessions, devices, credentials, challenges,
            passwordEncoder, new GateProperties(300), clock);
    private final Device device = new Device("dev_1", "us_1", NOW.minusSeconds(100));

    @BeforeEach
    void setUp() {
        when(sessions.authenticate("access", "dev_1"))
                .thenReturn(new AuthenticatedUser("us_1", "dev_1"));
        when(devices.findByDeviceIdAndUserId("dev_1", "us_1")).thenReturn(Optional.of(device));
    }

    @Test
    void PIN_step_up은_credential과_기기시각을_함께_갱신한다() {
        AuthCredential credential = AuthCredential.pin(
                "cr_pin", "us_1", "dev_1", passwordEncoder.encode("1234"), NOW.minusSeconds(100));
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(credential));

        StepUpResponse response = service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.PIN, "1234", null, null));

        assertThat(response.verifiedAt()).isEqualTo(NOW);
        assertThat(response.validForSec()).isEqualTo(300);
        assertThat(credential.getLastUsedAt()).isEqualTo(NOW);
        assertThat(device.getLastSensitiveAuthAt()).isEqualTo(NOW);
    }

    @Test
    void PIN_형식오류와_불일치와_미등록은_각각_거부한다() {
        assertError(ErrorCode.VALIDATION_ERROR, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.PIN, "12ab", null, null)));

        AuthCredential credential = AuthCredential.pin(
                "cr_pin", "us_1", "dev_1", passwordEncoder.encode("1234"), NOW);
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.PIN))
                .thenReturn(Optional.of(credential), Optional.empty());
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.PIN, "9999", null, null)));
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.PIN, "1234", null, null)));
        assertThat(device.getLastSensitiveAuthAt()).isNull();
    }

    @Test
    void 정상_생체서명은_step_up을_완료하고_challenge는_재사용할_수_없다() throws Exception {
        KeyPair pair = keyPair();
        AuthCredential credential = biometricCredential(pair);
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));
        BiometricChallengeStore.IssuedChallenge issued = challenges.issue(
                "us_1", "dev_1", BiometricChallengePurpose.STEP_UP);
        String signature = sign(pair, issued.challenge());

        service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, issued.challengeId(), signature));

        assertThat(credential.getLastUsedAt()).isEqualTo(NOW);
        assertThat(device.getLastSensitiveAuthAt()).isEqualTo(NOW);
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, issued.challengeId(), signature)));
    }

    @Test
    void 잘못된_목적_기기_서명은_실패하고_challenge를_소비한다() throws Exception {
        KeyPair pair = keyPair();
        AuthCredential credential = biometricCredential(pair);
        when(credentials.findByUserIdAndDeviceIdAndCredentialType("us_1", "dev_1", CredentialType.BIOMETRIC))
                .thenReturn(Optional.of(credential));

        BiometricChallengeStore.IssuedChallenge login = challenges.issue(
                "us_1", "dev_1", BiometricChallengePurpose.LOGIN);
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, login.challengeId(), "bad")));

        BiometricChallengeStore.IssuedChallenge otherDevice = challenges.issue(
                "us_1", "dev_other", BiometricChallengePurpose.STEP_UP);
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, otherDevice.challengeId(), "bad")));

        BiometricChallengeStore.IssuedChallenge badSignature = challenges.issue(
                "us_1", "dev_1", BiometricChallengePurpose.STEP_UP);
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, badSignature.challengeId(), "bad")));
        assertError(ErrorCode.AUTH_FAILED, () -> service.verify("Bearer access", "dev_1",
                new StepUpRequest(StepUpMethod.BIOMETRIC, null, badSignature.challengeId(), "bad")));
        assertThat(device.getLastSensitiveAuthAt()).isNull();
    }

    @Test
    void Access_Token의_기기와_요청기기가_다르면_실패한다() {
        when(sessions.authenticate("access", "dev_other"))
                .thenThrow(new ApiException(ErrorCode.DEVICE_NOT_REGISTERED, "기기가 다릅니다"));

        assertError(ErrorCode.DEVICE_NOT_REGISTERED, () -> service.verify("Bearer access", "dev_other",
                new StepUpRequest(StepUpMethod.PIN, "1234", null, null)));
    }

    private AuthCredential biometricCredential(KeyPair pair) {
        String publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
        return AuthCredential.biometric("cr_bio", "us_1", "dev_1", publicKey, NOW.minusSeconds(100));
    }

    private static KeyPair keyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private static String sign(KeyPair pair, String challenge) throws Exception {
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(Base64.getUrlDecoder().decode(challenge));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(signer.sign());
    }

    private static void assertError(ErrorCode code, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
                exception -> assertThat(exception.code()).isEqualTo(code));
    }
}

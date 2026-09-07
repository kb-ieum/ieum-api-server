package com.kbieum.backend;

import com.kbieum.backend.auth.device.Device;
import com.kbieum.backend.auth.device.DeviceRepository;
import com.kbieum.backend.auth.user.User;
import com.kbieum.backend.auth.user.UserRepository;
import com.kbieum.backend.auth.credential.AuthCredential;
import com.kbieum.backend.auth.credential.AuthCredentialRepository;
import com.kbieum.backend.auth.credential.CredentialType;
import com.kbieum.backend.auth.session.AuthSession;
import com.kbieum.backend.auth.session.AuthSessionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "spring.ai.openai.api-key=test-only-not-a-real-key",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Transactional
class AuthPersistenceTest {
    private static final Instant NOW = Instant.parse("2026-09-07T00:00:00Z");

    @Autowired UserRepository users;
    @Autowired DeviceRepository devices;
    @Autowired AuthCredentialRepository credentials;
    @Autowired AuthSessionRepository sessions;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    private void registerDevice() {
        users.saveAndFlush(new User("auth-test-user", "test-phone", NOW));
        devices.saveAndFlush(new Device("auth-test-device", "auth-test-user", NOW));
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void userAndDeviceRoundTripAndSensitiveAuthenticationIsPerDevice() {
        registerDevice();
        devices.saveAndFlush(new Device("other-device", "auth-test-user", NOW));
        devices.findById("auth-test-device").orElseThrow().recordSensitiveAuthentication(NOW);
        reload();

        assertThat(users.findByPhoneNumber("test-phone"))
                .get().extracting(User::getUserId).isEqualTo("auth-test-user");
        User user = users.findById("auth-test-user").orElseThrow();
        assertThat(user.getSignupAt()).isEqualTo(NOW);
        assertThat(user.getRepresentativeAccountId()).isNull();
        assertThat(user.getHomeAddressId()).isNull();
        assertThat(devices.findByDeviceIdAndUserId("auth-test-device", "other-user")).isEmpty();
        assertThat(devices.findByDeviceIdAndUserId("auth-test-device", "auth-test-user")
                .orElseThrow().getLastSensitiveAuthAt()).isEqualTo(NOW);
        assertThat(devices.findById("other-device").orElseThrow().getLastSensitiveAuthAt()).isNull();
    }

    @Test
    void bcryptHashRoundTripsWithoutRawPin() {
        registerDevice();
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String hash = encoder.encode("1234");
        credentials.saveAndFlush(AuthCredential.pin("pin", "auth-test-user", "auth-test-device", hash, NOW));
        reload();

        AuthCredential stored = credentials.findByUserIdAndDeviceIdAndCredentialType(
                "auth-test-user", "auth-test-device", CredentialType.PIN).orElseThrow();
        assertThat(stored.getCredentialKey()).isEqualTo(hash).isNotEqualTo("1234");
        assertThat(encoder.matches("1234", stored.getCredentialKey())).isTrue();
        assertThat(encoder.matches("4321", stored.getCredentialKey())).isFalse();
        stored.recordUsage(NOW.plusSeconds(1));
        reload();
        assertThat(credentials.findById("pin").orElseThrow().getLastUsedAt()).isEqualTo(NOW.plusSeconds(1));
    }

    @Test
    void storedPublicKeyCanVerifyP256Signature() throws Exception {
        registerDevice();
        // JVM-generated fixture tests storage interoperability, not Android hardware behavior.
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        var pair = generator.generateKeyPair();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded());
        credentials.saveAndFlush(AuthCredential.biometric(
                "bio", "auth-test-user", "auth-test-device", encoded, NOW));
        reload();

        AuthCredential stored = credentials.findByUserIdAndDeviceIdAndCredentialType(
                "auth-test-user", "auth-test-device", CredentialType.BIOMETRIC).orElseThrow();
        assertThat(stored.getCredentialKey()).isEqualTo(encoded);
        var publicKey = KeyFactory.getInstance("EC").generatePublic(
                new X509EncodedKeySpec(Base64.getUrlDecoder().decode(stored.getCredentialKey())));
        byte[] challenge = new byte[32];
        new java.security.SecureRandom().nextBytes(challenge);
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(challenge);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        assertThat(verifier.verify(signature)).isTrue();
    }

    @Test
    void tokenHashesRoundTripAndRevocationPersists() throws Exception {
        registerDevice();
        // Test data only: production token hash algorithm is not decided by this test.
        String accessHash = hashFixture("access-fixture");
        String refreshHash = hashFixture("refresh-fixture");
        sessions.saveAndFlush(new AuthSession("auth-session", "auth-test-user", "auth-test-device",
                accessHash, refreshHash, NOW, NOW.plusSeconds(60)));
        reload();

        AuthSession stored = sessions.findByRefreshTokenHash(refreshHash).orElseThrow();
        assertThat(stored.getAccessTokenHash()).isEqualTo(accessHash);
        assertThat(stored.getRevokedAt()).isNull();
        assertThat(stored.getExpiresAt()).isEqualTo(NOW.plusSeconds(60));
        stored.revoke(NOW.plusSeconds(1));
        reload();
        assertThat(sessions.findByAccessTokenHash(accessHash).orElseThrow().getRevokedAt())
                .isEqualTo(NOW.plusSeconds(1));
    }

    private String hashFixture(String token) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void unknownUserIsRejectedByDeviceForeignKey() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO device(device_id, user_id, registered_at) VALUES ('orphan', 'missing', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"user_id", "device_id"})
    void credentialForeignKeysRejectMissingParents(String column) {
        registerDevice();
        credentials.saveAndFlush(AuthCredential.pin("pin", "auth-test-user", "auth-test-device", "hash-fixture", NOW));
        assertThatThrownBy(() -> jdbc.update("UPDATE auth_credential SET " + column + " = 'missing'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"user_id", "device_id"})
    void sessionForeignKeysRejectMissingParents(String column) {
        registerDevice();
        sessions.saveAndFlush(new AuthSession("session", "auth-test-user", "auth-test-device",
                "hash-fixture", "hash-fixture", NOW, NOW));
        assertThatThrownBy(() -> jdbc.update("UPDATE auth_session SET " + column + " = 'missing'"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicatePrimaryKeyIsRejected() {
        registerDevice();
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO \"user\"(user_id, phone_number, signup_at) VALUES ('auth-test-user', 'test', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void requiredPhoneNumberCannotBeNull() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO \"user\"(user_id, signup_at) VALUES ('missing-phone', now())"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownCredentialTypeIsRejected() {
        registerDevice();
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO auth_credential(credential_id, user_id, device_id, credential_type, credential_key, created_at)
                VALUES ('invalid', 'auth-test-user', 'auth-test-device', 'PASSWORD', 'fixture', now())
                """))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void phoneNumberIsUnique() {
        users.saveAndFlush(new User("first", "same-phone", NOW));
        assertThatThrownBy(() -> users.saveAndFlush(new User("second", "same-phone", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void oneCredentialTypeIsAllowedPerDevice() {
        registerDevice();
        credentials.saveAndFlush(AuthCredential.pin(
                "first-pin", "auth-test-user", "auth-test-device", "first-hash", NOW));
        assertThatThrownBy(() -> credentials.saveAndFlush(AuthCredential.pin(
                "second-pin", "auth-test-user", "auth-test-device", "second-hash", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void credentialUserMustOwnDevice() {
        registerDevice();
        users.saveAndFlush(new User("other-user", "other-phone", NOW));
        assertThatThrownBy(() -> credentials.saveAndFlush(AuthCredential.pin(
                "wrong-owner", "other-user", "auth-test-device", "hash", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tokenHashesAreUnique() {
        registerDevice();
        sessions.saveAndFlush(new AuthSession("first", "auth-test-user", "auth-test-device",
                "same-access", "first-refresh", NOW, NOW.plusSeconds(60)));
        assertThatThrownBy(() -> sessions.saveAndFlush(new AuthSession(
                "second", "auth-test-user", "auth-test-device",
                "same-access", "second-refresh", NOW, NOW.plusSeconds(60))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void biometricPublicKeyCanBeReplacedButPinCannot() {
        AuthCredential biometric = AuthCredential.biometric(
                "bio", "user", "device", "old-key", NOW);
        biometric.replaceBiometricPublicKey("new-key");
        assertThat(biometric.getCredentialKey()).isEqualTo("new-key");

        AuthCredential pin = AuthCredential.pin("pin", "user", "device", "hash", NOW);
        assertThatThrownBy(() -> pin.replaceBiometricPublicKey("key"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void credentialAndSessionColumnsMatchSpecifiedPersistenceBoundary() {
        assertThat(jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'auth_credential'
                """, String.class)).containsExactlyInAnyOrder("credential_id", "user_id", "device_id",
                "credential_type", "credential_key", "created_at", "last_used_at");
        assertThat(jdbc.queryForList("""
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'auth_session'
                """, String.class)).containsExactlyInAnyOrder("session_id", "user_id", "device_id",
                "access_token_hash", "refresh_token_hash", "issued_at", "expires_at", "revoked_at");
    }
}

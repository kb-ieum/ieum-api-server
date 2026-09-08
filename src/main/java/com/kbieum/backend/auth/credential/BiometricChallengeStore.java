package com.kbieum.backend.auth.credential;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class BiometricChallengeStore {
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Duration ttl;
    private final Clock clock;

    public BiometricChallengeStore(BiometricProperties properties, Clock clock) {
        this.ttl = properties.biometricChallengeTtl();
        this.clock = clock;
    }

    public IssuedChallenge issue(String userId, String deviceId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        entries.put(challenge, new Entry(userId, deviceId, bytes, clock.instant().plus(ttl)));
        return new IssuedChallenge(challenge, ttl);
    }

    public Optional<Entry> consume(String challenge) {
        if (challenge == null) return Optional.empty();
        Entry entry = entries.remove(challenge);
        if (entry == null || !clock.instant().isBefore(entry.expiresAt())) return Optional.empty();
        return Optional.of(entry);
    }

    public record IssuedChallenge(String challenge, Duration expiresIn) {}
    public record Entry(String userId, String deviceId, byte[] bytes, Instant expiresAt) {}
}

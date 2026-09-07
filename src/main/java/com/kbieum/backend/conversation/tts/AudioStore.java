package com.kbieum.backend.conversation.tts;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 합성된 오디오를 {@code app.tts.storage-path}에 저장·조회·정리한다 — ieum-spec/shared/03-api-contract.md
 * 8절 "해커톤: 앱 컨테이너 로컬 파일시스템(인스턴스 1개 고정 전제)".
 *
 * <p>수명은 파일의 마지막 수정 시각으로 판단한다 — 별도 메타데이터 저장소를 두지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class AudioStore {

    private final TtsProperties properties;

    /** @return 새로 만든 오디오 파일의 id({@code GET /media/tts/{id}.mp3}에 그대로 쓰인다). */
    String save(byte[] audio) {
        try {
            Path dir = storageDir();
            Files.createDirectories(dir);
            String audioId = UUID.randomUUID().toString().replace("-", "");
            Files.write(dir.resolve(fileName(audioId)), audio);
            return audioId;
        } catch (IOException e) {
            throw new UncheckedIOException("TTS 오디오 저장 실패", e);
        }
    }

    /** @return 존재하고 만료되지 않았으면 오디오 바이트, 없거나 만료됐으면 empty(만료 파일은 지운다). */
    Optional<byte[]> read(String audioId) {
        Path file = storageDir().resolve(fileName(audioId));
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        if (isExpired(file)) {
            deleteQuietly(file);
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException("TTS 오디오 읽기 실패: " + audioId, e);
        }
    }

    /** 만료된 파일을 전부 지운다 — {@link AudioCleanupScheduler}가 주기적으로 부른다. */
    void cleanupExpired() {
        Path dir = storageDir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(this::isExpired).forEach(this::deleteQuietly);
        } catch (IOException e) {
            log.warn("TTS 오디오 정리 중 디렉터리 읽기 실패: {}", e.toString());
        }
    }

    private boolean isExpired(Path file) {
        try {
            Instant lastModified = Files.getLastModifiedTime(file).toInstant();
            return lastModified.plus(properties.audioTtl()).isBefore(Instant.now());
        } catch (IOException e) {
            return false; // 상태를 못 읽으면 지우지 않는다 — 보수적으로 둔다.
        }
    }

    private void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("TTS 오디오 삭제 실패: {}", file, e);
        }
    }

    private Path storageDir() {
        return Path.of(properties.storagePath());
    }

    private String fileName(String audioId) {
        return audioId + "." + properties.format();
    }
}

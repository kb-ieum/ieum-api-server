package com.kbieum.backend.conversation.tts;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 완료 조건: "MP3로 저장 + 30분 TTL 후 삭제". 실제 30분을 기다리지 않기 위해
 * 파일의 mtime을 직접 과거로 돌려서 만료를 흉내낸다.
 */
class AudioStoreTest {

    @TempDir
    Path storageDir;

    @Test
    void 저장한_오디오를_같은_id로_그대로_읽는다() {
        AudioStore store = newStore(Duration.ofMinutes(30));
        byte[] audio = {1, 2, 3, 4};

        String audioId = store.save(audio);
        Optional<byte[]> read = store.read(audioId);

        assertThat(read).isPresent();
        assertThat(read.get()).isEqualTo(audio);
        assertThat(storageDir.resolve(audioId + ".mp3")).exists();
    }

    @Test
    void 없는_id는_empty다() {
        AudioStore store = newStore(Duration.ofMinutes(30));

        assertThat(store.read("no-such-id")).isEmpty();
    }

    @Test
    void ttl이_지난_파일은_읽으면_empty이고_그_자리에서_지워진다() throws IOException {
        AudioStore store = newStore(Duration.ofMinutes(30));
        String audioId = store.save(new byte[] {9});
        makeOld(audioId, Duration.ofMinutes(31));

        Optional<byte[]> read = store.read(audioId);

        assertThat(read).isEmpty();
        assertThat(storageDir.resolve(audioId + ".mp3")).doesNotExist();
    }

    @Test
    void cleanupExpired은_만료된_파일만_지우고_안_지난_파일은_남긴다() throws IOException {
        AudioStore store = newStore(Duration.ofMinutes(30));
        String freshId = store.save(new byte[] {1});
        String staleId = store.save(new byte[] {2});
        makeOld(staleId, Duration.ofMinutes(31));

        store.cleanupExpired();

        assertThat(storageDir.resolve(freshId + ".mp3")).exists();
        assertThat(storageDir.resolve(staleId + ".mp3")).doesNotExist();
    }

    private void makeOld(String audioId, Duration age) throws IOException {
        Path file = storageDir.resolve(audioId + ".mp3");
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(age)));
    }

    private AudioStore newStore(Duration ttl) {
        TtsProperties properties = new TtsProperties(
                "key", Duration.ofSeconds(5), "mp3", ttl, storageDir.toString(), "voice", "model");
        return new AudioStore(properties);
    }
}

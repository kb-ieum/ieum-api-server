package com.kbieum.backend.conversation.tts;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * {@code app.tts.audio-ttl}(30분)이 지난 오디오 파일을 주기적으로 지운다.
 *
 * <p>정리 주기 자체(5분)는 TTL과 별개의 구현 세부사항이라 {@code app.tts.*} 설정으로 빼지
 * 않았다 — "만료 후 최대 5분 안에 지워진다" 정도의 여유면 충분하고, docs 어디에도 정리
 * 주기에 대한 요구사항이 없다.
 */
@Component
@RequiredArgsConstructor
class AudioCleanupScheduler {

    private static final long CLEANUP_INTERVAL_MS = 5 * 60 * 1000;

    private final AudioStore audioStore;

    @Scheduled(fixedDelay = CLEANUP_INTERVAL_MS)
    void cleanup() {
        audioStore.cleanupExpired();
    }
}

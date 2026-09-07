package com.kbieum.backend.conversation.api;

import com.kbieum.backend.contract.envelope.Envelope;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ★ 이슈 #1 전용 임시 목 서비스. 실제 파이프라인이 없어도 대화 API의 접수-폴링 왕복
 * 전체를 검증하기 위한 것이다.
 *
 * <p>다음 이슈들이 이 클래스를 대체한다:
 * <ul>
 *   <li>이슈 #2 — 진짜 세션 저장소(TTL 30분, 업무 대기열)가 {@code sessionsByDevice}를 대체</li>
 *   <li>이슈 #4 — LLM 턴 파싱이 고정 응답 문구를 대체</li>
 *   <li>이슈 #6 — ActionHandler 디스패치가 이 서비스 전체를 대체</li>
 * </ul>
 */
@Slf4j
@Service
public class ConversationMockService {

    /** 폴링 흐름(processing → ready)이 실제로 보이도록 두는 인위적 지연. */
    private static final Duration MOCK_PROCESSING_DELAY = Duration.ofMillis(800);

    private final Map<String, String> sessionsByDevice = new ConcurrentHashMap<>();
    private final Map<String, PendingTurn> pendingTurns = new ConcurrentHashMap<>();

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    public MessageAcceptedResponse accept(String deviceId, MessageRequest request) {
        // ★ 임시: 기기당 세션 하나만 재사용한다. 유휴 30분 TTL·재생성 규칙은 이슈 #2에서 구현한다.
        String sessionId = sessionsByDevice.computeIfAbsent(deviceId, id -> newId("cs"));
        String requestId = newId("rq");
        pendingTurns.put(requestId, new PendingTurn(Instant.now(), request.text()));
        log.debug("발화 접수: device={} session={} requestId={} text={}", deviceId, sessionId, requestId, request.text());
        return new MessageAcceptedResponse(sessionId, requestId, pollAfterMs);
    }

    public TurnPollResponse poll(String requestId) {
        PendingTurn turn = pendingTurns.get(requestId);
        if (turn == null) {
            return TurnPollResponse.failed("요청을 찾을 수 없어요. 다시 말씀해 주시겠어요?");
        }
        boolean stillProcessing = Duration.between(turn.createdAt(), Instant.now())
                .compareTo(MOCK_PROCESSING_DELAY) < 0;
        if (stillProcessing) {
            return TurnPollResponse.processing();
        }
        Envelope envelope = Envelope.of(
                "네, 말씀하신 내용을 받았어요. (\"%s\" — 아직 실제 파이프라인은 연결 전이에요)"
                        .formatted(turn.rawText())
        );
        return TurnPollResponse.ready(envelope);
    }

    private static String newId(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private record PendingTurn(Instant createdAt, String rawText) {
    }
}

package com.kbieum.backend.conversation.api;

import com.kbieum.backend.contract.envelope.Envelope;
import com.kbieum.backend.conversation.session.Session;
import com.kbieum.backend.conversation.session.SessionStore;
import com.kbieum.backend.conversation.turn.TurnResultRegistry;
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
 *   <li>이슈 #4 — LLM 턴 파싱이 고정 응답 문구를 대체</li>
 *   <li>이슈 #6 — ActionHandler 디스패치({@code conversation/turn})가 이 서비스 전체를
 *       대체한다. 그 전까지는 발화 접수·목 폴링만 여기서 하고, action 완료로 이미 준비된
 *       결과는 {@link TurnResultRegistry}에서 함께 확인한다.</li>
 * </ul>
 *
 * <p>세션은 {@link SessionStore}(이슈 #2)가 유휴 30분 TTL로 관리한다. 인증이 아직 없어
 * {@code deviceId}를 세션의 {@code userId} 자리에 임시로 쓴다 — 진짜 사용자 식별은 auth
 * 레인 몫이다.
 */
@Slf4j
@Service
public class ConversationMockService {

    /** 폴링 흐름(processing → ready)이 실제로 보이도록 두는 인위적 지연. */
    private static final Duration MOCK_PROCESSING_DELAY = Duration.ofMillis(800);

    private final SessionStore sessionStore;
    private final TurnResultRegistry turnResultRegistry;
    private final Map<String, String> sessionIdByDevice = new ConcurrentHashMap<>();
    private final Map<String, PendingTurn> pendingTurns = new ConcurrentHashMap<>();

    @Value("${app.session.poll-after-ms}")
    private long pollAfterMs;

    public ConversationMockService(SessionStore sessionStore, TurnResultRegistry turnResultRegistry) {
        this.sessionStore = sessionStore;
        this.turnResultRegistry = turnResultRegistry;
    }

    public MessageAcceptedResponse accept(String deviceId, MessageRequest request) {
        String sessionId = resolveSession(deviceId).getSessionId();
        String requestId = newId("rq");
        pendingTurns.put(requestId, new PendingTurn(Instant.now(), request.text()));
        log.debug("발화 접수: device={} session={} requestId={} text={}", deviceId, sessionId, requestId, request.text());
        return new MessageAcceptedResponse(sessionId, requestId, pollAfterMs);
    }

    /** 기억해둔 세션이 아직 살아 있으면 그대로 쓰고, 없거나 유휴 TTL을 넘겼으면 새로 만든다. */
    private Session resolveSession(String deviceId) {
        String rememberedId = sessionIdByDevice.get(deviceId);
        if (rememberedId != null) {
            var existing = sessionStore.find(rememberedId);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Session session = sessionStore.create(deviceId);
        sessionIdByDevice.put(deviceId, session.getSessionId());
        return session;
    }

    public TurnPollResponse poll(String requestId) {
        var resolved = turnResultRegistry.find(requestId);
        if (resolved.isPresent()) {
            return TurnPollResponse.ready(resolved.get());
        }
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

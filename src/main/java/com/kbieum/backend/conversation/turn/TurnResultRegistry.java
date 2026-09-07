package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.envelope.Envelope;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code requestId → 완성된 } {@link Envelope}. {@link TurnResumePortImpl}이 action 완료
 * 결과를 여기 적어두면 {@code conversation/api}의 폴링({@code GET
 * /conversations/messages/{request_id}})이 읽어간다.
 *
 * <p>★ 이슈 #1의 {@code ConversationMockService.pendingTurns}와는 다른 경로다 — 그쪽은
 * 아직 파싱 전이라 목 지연만 흉내내고, 이건 실제 action 결과가 준비된 것이다. 이슈 #4가
 * LLM 파싱을 붙이면 두 경로가 한 파이프라인으로 합쳐진다.
 */
@Component
public class TurnResultRegistry {

    private final Map<String, Envelope> results = new ConcurrentHashMap<>();

    public void put(String requestId, Envelope envelope) {
        results.put(requestId, envelope);
    }

    public Optional<Envelope> find(String requestId) {
        return Optional.ofNullable(results.get(requestId));
    }
}

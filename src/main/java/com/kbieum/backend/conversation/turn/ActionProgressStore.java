package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.value.ActionProgressId;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ★ 임시 인메모리 저장소. 진짜 {@code ACTION_PROGRESS}는 관계형 테이블이어야 하지만
 * (docs/backend/03-database.md 3절) 그 스키마·리포지토리는 channel(레인 B)이 아직 붙이지
 * 않았다. 이슈 #6은 {@link ActionDispatcher}로의 왕복 배선을 증명하는 것이 목적이라,
 * 여기서는 스텁 핸들러가 필요로 하는 최소 상태(어느 세션·어느 action인지)만 들고 있는다.
 *
 * <p>channel이 실제 {@code ACTION_PROGRESS} 영속 구현을 붙이면 이 클래스는 지운다.
 */
@Component
public class ActionProgressStore {

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    /** 큐 항목이 {@code in_progress}로 승격될 때 그 진입 action의 진행 기록을 만든다. */
    public ActionProgressId create(String userId, String sessionId, ActionId actionId) {
        ActionProgressId id = new ActionProgressId("ap_" + newLocalId());
        entries.put(id.value(), new Entry(userId, sessionId, actionId, Map.of()));
        return id;
    }

    public Optional<Entry> find(ActionProgressId id) {
        return Optional.ofNullable(entries.get(id.value()));
    }

    private static String newLocalId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /** @param fields 지금까지 채워진 필드. field 갱신 엔드포인트(PATCH .../fields)는 이슈 #6 범위 밖이라 항상 빈 맵이다. */
    public record Entry(String userId, String sessionId, ActionId actionId, Map<String, Object> fields) {
    }
}

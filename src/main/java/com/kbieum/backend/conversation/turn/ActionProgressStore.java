package com.kbieum.backend.conversation.turn;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ★ 임시 인메모리 저장소. 진짜 {@code ACTION_PROGRESS}는 관계형 테이블이어야 하지만
 * (docs/backend/03-database.md 3절) 그 스키마·리포지토리는 channel(레인 B)이 아직 붙이지
 * 않았다. 이슈 #6은 {@link ActionDispatcher}로의 왕복 배선을 증명하는 것이 목적이라,
 * 여기서는 스텁 핸들러가 필요로 하는 최소 상태(어느 세션·어느 action인지)만 들고 있는다.
 *
 * <p>이슈 #30에서 {@code GET}/{@code PATCH .../fields}를 위해 필드 값·{@code filled_via}·
 * 완료 여부를 함께 들고 있도록 넓혔다 — 여전히 인메모리 스텁이다.
 *
 * <p>channel이 실제 {@code ACTION_PROGRESS} 영속 구현을 붙이면 이 클래스는 지운다.
 */
@Component
public class ActionProgressStore {

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    /** 초기 필드 없이 만든다({@code voice}로 채워진 슬롯이 없는 경우). */
    public ActionProgressId create(String userId, String sessionId, ActionId actionId) {
        return create(userId, userId, sessionId, actionId, Map.of(), null, null, null);
    }

    /**
     * 큐 항목이 {@code in_progress}로 승격될 때 그 진입 action의 진행 기록을 만든다.
     *
     * @param initialFields 발화에서 이미 채워진 슬롯(voice로 채워진 값). {@code null} 허용.
     */
    public ActionProgressId create(String userId, String sessionId, ActionId actionId, Map<String, Object> initialFields) {
        return create(userId, userId, sessionId, actionId, initialFields, null, null, null);
    }

    public ActionProgressId create(String userId, String deviceId, String sessionId, ActionId actionId,
                                   Map<String, Object> initialFields, String taskInstanceId,
                                   ProgressId progressId, ActionProgressId parentActionProgressId) {
        ActionProgressId id = new ActionProgressId("ap_" + newLocalId());
        Entry entry = new Entry(userId, deviceId, sessionId, actionId, taskInstanceId, progressId,
                parentActionProgressId,
                new ConcurrentHashMap<>(), new ConcurrentHashMap<>(), new AtomicBoolean(false));
        if (initialFields != null) {
            initialFields.forEach((key, value) -> {
                if (value != null) {
                    entry.fields().put(key, value);
                    entry.filledVia().put(key, "voice");
                }
            });
        }
        entries.put(id.value(), entry);
        return id;
    }

    public Optional<Entry> find(ActionProgressId id) {
        return Optional.ofNullable(entries.get(id.value()));
    }

    /** 부분 갱신 — {@code PATCH .../fields}. 이 경로로 채운 값은 {@code filled_via = "touch"}다. */
    public void updateFields(ActionProgressId id, Map<String, Object> updates) {
        updateFields(id, updates, "touch");
    }

    /**
     * 값 출처를 직접 지정해 병합한다. 채팅 자유발화로 이어서 채운 값은 {@code "voice"} —
     * 진입 시 슬롯과 같은 라벨이다({@link #create}). {@code PATCH .../fields}는 여전히
     * {@link #updateFields(ActionProgressId, Map)}로 "touch"를 쓴다.
     */
    public void updateFields(ActionProgressId id, Map<String, Object> updates, String filledVia) {
        Entry entry = entries.get(id.value());
        if (entry == null) {
            return;
        }
        updates.forEach((key, value) -> {
            entry.fields().put(key, value);
            entry.filledVia().put(key, filledVia);
        });
    }

    /** {@code /complete}가 성공(COMPLETED)했을 때 표시한다 — 재제출 시 409 판정에 쓴다. */
    public void markCompleted(ActionProgressId id) {
        Entry entry = entries.get(id.value());
        if (entry != null) {
            entry.completed().set(true);
        }
    }

    private static String newLocalId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /**
     * @param fields    현재까지 채워진 값. key → 원값.
     * @param filledVia key → {@code "voice" | "touch"}. 값이 없는 키는 미기재.
     * @param completed {@code /complete}가 이미 성공했는지 — {@code true}면 재제출은 409.
     */
    public record Entry(String userId, String deviceId, String sessionId, ActionId actionId,
                         String taskInstanceId, ProgressId progressId,
                         ActionProgressId parentActionProgressId,
                         Map<String, Object> fields, Map<String, String> filledVia, AtomicBoolean completed) {
    }
}

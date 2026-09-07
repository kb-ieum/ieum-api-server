package com.kbieum.backend.contract.port;

import com.kbieum.backend.contract.action.ActionId;
import com.kbieum.backend.contract.value.ActionProgressId;
import com.kbieum.backend.contract.value.ProgressId;

import java.util.List;
import java.util.Map;

/**
 * {@code channel} 모듈(레인 B)이 구현한다.
 * action 핸들러({@code finance}/{@code visit}/{@code schedule}/{@code auth})가 단계 완료를
 * 알릴 때 이 포트를 부른다 — <b>{@code channel}을 직접 부르지 않는다</b>(R1).
 */
public interface TaskProgressPort {

    /**
     * {@code in_progress} 전환 시 {@code TASK_INSTANCE} +
     * <b>전 단계 {@code TASK_STEP_PROGRESS}(pending)</b>를 만든다.
     *
     * <p>★ 전 단계를 미리 만드는 것이 중요하다 — 도달할 때 만들면
     * {@code GET /reservations}의 {@code pending_visits}("예약 미정")를 조회할 수 없다.
     *
     * <p>업무유형은 {@code action_id → TASK_STEP → TASK_TYPE} 조인으로 얻는다.
     *
     * @return {@code TASK_INSTANCE.instance_id}
     */
    String createInstance(String userId, String sessionId, ActionId actionId);

    /** 현재 대기 단계 조회. */
    StepView currentStep(String taskInstanceId);

    void completeStep(ProgressId progressId);

    void failStep(ProgressId progressId);

    /** ★ {@code failed}와 구분한다 — 성공률 분모에서 {@code abandoned}는 제외된다. */
    void abandonInstance(String taskInstanceId);

    /** action 진행 기록 ({@code ACTION_PROGRESS}). */
    void recordAction(ActionProgressId apId, ActionId id,
                      Map<String, Object> payload, boolean success);

    /**
     * @param expectedDurationMin {@code TASK_STEP.expected_duration_min} — 지점에서 걸리는
     *        시간(분). {@code ACTION_MASTER.default_duration_sec}(앱 안 조작 시간, 초)과 다르다.
     */
    record StepView(String stepId, ProgressId progressId, int stepOrder,
                    ActionId stepActionId, List<ActionId> requiredGates,
                    boolean inPerson, int expectedDurationMin) {
    }
}

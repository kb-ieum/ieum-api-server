package com.kbieum.backend.channel.rule;

import com.kbieum.backend.channel.master.ChannelTask.Step;
import java.util.List;
import java.util.Set;

/** 판정 사유는 서버 내부 값이며 CHANNEL_SWITCH_SUGGESTED 응답에 노출하지 않는다. */
public record ChannelPlan(Verdict verdict, int difficulty, List<StepDecision> steps) {
    public ChannelPlan { steps = List.copyOf(steps); }

    public enum Verdict { FULLY_REMOTE, MIXED, FULLY_IN_PERSON }
    public enum Channel { REMOTE, IN_PERSON }
    public enum Reason { REMOTE_AVAILABLE, PHYSICAL_SIGNATURE, PHYSICAL_PICKUP, UNSUPPORTED_ACTION, CONSULTATION }
    public record StepDecision(Step step, Channel channel, Reason reason) {}

    public List<StepDecision> visitSteps() {
        return steps.stream().filter(step -> step.channel() == Channel.IN_PERSON).toList();
    }

    /** 현재 완료 상태에서 실행 가능한 비대면 단계만 반환한다. 완료 후 다시 평가한다. */
    public List<StepDecision> readyRemoteSteps(Set<String> completedStepIds) {
        return steps.stream()
                .filter(step -> step.channel() == Channel.REMOTE)
                .filter(step -> !completedStepIds.contains(step.step().id()))
                .filter(step -> step.step().preconditionStepId() == null
                        || completedStepIds.contains(step.step().preconditionStepId()))
                .toList();
    }
}

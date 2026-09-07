package com.kbieum.backend.channel.rule;

import com.kbieum.backend.channel.master.ChannelTask;
import com.kbieum.backend.channel.master.ChannelTask.*;
import com.kbieum.backend.channel.rule.ChannelPlan.*;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** CHN-01. 마스터 스냅샷만으로 판정하며 DB, 세션, LLM에 접근하지 않는다. */
@Component
public class ChannelRuleEvaluator {
    private static final Set<String> CONSULTATIONS = Set.of("FR-S-FIN-08", "FR-S-FIN-09", "FR-S-FIN-10");
    private final ChannelRuleProperties properties;

    public ChannelRuleEvaluator(ChannelRuleProperties properties) { this.properties = properties; }

    public Optional<ChannelPlan> evaluate(ChannelTask task) {
        if (task.domain() != Domain.FIN || task.taskTypeId().equals("FR-S-FIN-14") || task.steps().isEmpty()) {
            return Optional.empty();
        }
        var decisions = task.steps().stream().sorted(Comparator.comparingInt(Step::order))
                .map(step -> decide(step, CONSULTATIONS.contains(task.taskTypeId()))).toList();
        long inPerson = decisions.stream().filter(step -> step.channel() == Channel.IN_PERSON).count();
        Verdict verdict = inPerson == 0 ? Verdict.FULLY_REMOTE
                : inPerson == decisions.size() ? Verdict.FULLY_IN_PERSON : Verdict.MIXED;
        int difficulty = task.steps().stream().mapToInt(this::difficulty).sum();
        return Optional.of(new ChannelPlan(verdict, difficulty, decisions));
    }

    private StepDecision decide(Step step, boolean consultation) {
        Reason reason;
        if (consultation) reason = Reason.CONSULTATION;
        else if (step.signature() == Signature.PHYSICAL_REQUIRED) reason = Reason.PHYSICAL_SIGNATURE;
        else if (step.delivery() == Delivery.IN_PERSON_REQUIRED) reason = Reason.PHYSICAL_PICKUP;
        else if (!step.action().feasible() || step.gates().stream().anyMatch(gate -> !gate.feasible())) {
            reason = Reason.UNSUPPORTED_ACTION;
        } else reason = Reason.REMOTE_AVAILABLE;
        return new StepDecision(step, reason == Reason.REMOTE_AVAILABLE ? Channel.REMOTE : Channel.IN_PERSON, reason);
    }

    private int difficulty(Step step) {
        // docs/07 1절의 공식 우선. 선택 필드와 TASK_STEP action 자체의 가중치는 제외한다.
        int fields = step.action().fields().stream().filter(Field::required)
                .mapToInt(field -> 1 + properties.fieldWeights().get(field.type())).sum();
        return fields + step.gates().stream().mapToInt(Action::difficultyWeight).sum();
    }
}

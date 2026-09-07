package com.kbieum.backend.channel.master;

import com.kbieum.backend.contract.action.ActionId;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** 마스터를 읽는 어댑터가 구성할 불변 판정 입력. DB 엔티티나 외부 API DTO가 아니다. */
public record ChannelTask(String taskTypeId, Domain domain, List<Step> steps) {
    public ChannelTask {
        Objects.requireNonNull(taskTypeId);
        Objects.requireNonNull(domain);
        steps = List.copyOf(steps);
        var ids = new HashSet<String>();
        var orders = new HashSet<Integer>();
        for (Step step : steps) {
            if (!ids.add(step.id()) || !orders.add(step.order())) {
                throw new IllegalArgumentException("단계 ID와 순서는 중복될 수 없습니다");
            }
        }
        for (Step step : steps) {
            if (step.preconditionStepId() != null && steps.stream().noneMatch(previous ->
                    previous.id().equals(step.preconditionStepId()) && previous.order() < step.order())) {
                throw new IllegalArgumentException("선행조건은 같은 업무의 앞선 단계여야 합니다");
            }
        }
    }

    public enum Domain { FIN, LIFE }
    public enum Delivery { NOT_REQUIRED, POSTAL, IN_PERSON_REQUIRED }
    public enum Signature { NOT_REQUIRED, REMOTE_ALLOWED, PHYSICAL_REQUIRED }
    public enum FieldType { TEXT, REF, MONEY, DATE, TIME, DATETIME, ENUM, ACCOUNT_NO, PLACE, CHOICE }

    public record Field(FieldType type, boolean required) {
        public Field { Objects.requireNonNull(type); }
    }

    /** difficultyWeight는 ACTION_MASTER 값이며 게이트에서만 난이도에 더한다. */
    public record Action(ActionId id, boolean feasible, int difficultyWeight, List<Field> fields) {
        public Action {
            Objects.requireNonNull(id);
            if (difficultyWeight < 0) throw new IllegalArgumentException("음수 난이도는 사용할 수 없습니다");
            fields = List.copyOf(fields);
        }
    }

    public record Step(String id, int order, String preconditionStepId, Action action,
                       List<Action> gates, Delivery delivery, Signature signature,
                       int expectedDurationMin) {
        public Step {
            Objects.requireNonNull(id);
            Objects.requireNonNull(action);
            Objects.requireNonNull(delivery);
            Objects.requireNonNull(signature);
            if (order < 1 || expectedDurationMin < 0) {
                throw new IllegalArgumentException("단계 순서는 1 이상, 소요시간은 0 이상이어야 합니다");
            }
            gates = List.copyOf(gates);
            if (gates.stream().map(Action::id).distinct().count() != gates.size()) {
                throw new IllegalArgumentException("같은 게이트를 중복 적용할 수 없습니다");
            }
        }
    }
}

package com.kbieum.backend.channel.rule;

import static com.kbieum.backend.channel.rule.ChannelTestFixtures.*;
import static org.assertj.core.api.Assertions.*;

import com.kbieum.backend.channel.master.ChannelTask;
import com.kbieum.backend.channel.master.ChannelTask.*;
import com.kbieum.backend.channel.rule.ChannelPlan.*;
import com.kbieum.backend.contract.action.ActionId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ChannelRuleEvaluatorTests {
    private final ChannelRuleEvaluator evaluator = rules();

    @ParameterizedTest
    @CsvSource({"TEXT,2", "REF,2", "MONEY,2", "DATE,2", "TIME,2", "DATETIME,2", "ENUM,2", "ACCOUNT_NO,2", "PLACE,3", "CHOICE,4"})
    void 필수_필드는_개수와_타입부담을_함께_계산한다(FieldType type, int expected) {
        var action = new Action(ActionId.FIN_11_FAVORITE, true, 99, List.of(new Field(type, true)));
        var step = remoteStep("field", 1, null, action, List.of());
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-FIN-11", Domain.FIN, List.of(step)))
                .orElseThrow().difficulty()).isEqualTo(expected);
    }

    @Test
    void 송금은_완전비대면이고_난이도는_6이다() {
        var result = evaluator.evaluate(transfer()).orElseThrow();
        assertThat(result.verdict()).isEqualTo(Verdict.FULLY_REMOTE);
        assertThat(result.difficulty()).isEqualTo(6);
        assertThat(result.visitSteps()).isEmpty();
    }

    @Test
    void 자동이체_난이도는_8이며_선택필드는_제외한다() {
        var step = remoteStep("autopay", 1, null, action(ActionId.FIN_06_AUTOPAY, true,
                new Field(FieldType.REF, true), new Field(FieldType.MONEY, true),
                new Field(FieldType.ENUM, true), new Field(FieldType.PLACE, false)), List.of(selfAuth()));
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-FIN-06", Domain.FIN, List.of(step)))
                .orElseThrow().difficulty()).isEqualTo(8);
    }

    @Test
    void 혼합형_업무는_대면_단계만_방문하고_비대면_단계도_순서대로_추적한다() {
        // FR-S-FIN-07은 2026-09-08부터 완전대면 1단계로 바뀌어(kb-algorithm-study/ieum-spec#2)
        // 더 이상 혼합형의 실제 사례가 아니다. 이 테스트는 혼합형 판정 로직 자체(대면 단계만
        // 골라 방문, 비대면 단계는 선행조건 순으로 추적)를 여전히 검증해야 하므로 예외
        // 집합에 없는 임의의 task_type_id를 쓴다.
        var apply = remoteStep("apply", 1, null, action(ActionId.FIN_07_REISSUE_APPLY, true), List.of(selfAuth()));
        var pickup = step("pickup", 2, "apply", action(ActionId.FIN_07_REISSUE_PICKUP, false),
                List.of(), Delivery.IN_PERSON_REQUIRED, Signature.NOT_REQUIRED);
        var result = evaluator.evaluate(new ChannelTask("FR-S-FIN-90", Domain.FIN, List.of(pickup, apply))).orElseThrow();
        assertThat(result.verdict()).isEqualTo(Verdict.MIXED);
        assertThat(result.difficulty()).isEqualTo(2);
        assertThat(result.steps()).extracting(it -> it.step().id()).containsExactly("apply", "pickup");
        assertThat(result.visitSteps()).extracting(it -> it.step().id()).containsExactly("pickup");
        assertThat(result.readyRemoteSteps(Set.of())).extracting(it -> it.step().id()).containsExactly("apply");
        assertThat(result.readyRemoteSteps(Set.of("apply"))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"FR-S-FIN-07,FIN_07_REISSUE_APPLY", "FR-S-FIN-08,FIN_08_CONSULT_PRODUCT",
            "FR-S-FIN-09,FIN_09_CONSULT_LOAN", "FR-S-FIN-10,FIN_10_CONSULT_GENERAL"})
    void 완전대면_고정_업무는_action이_비대면가능해도_각_단계를_대면으로_고정한다(String type, ActionId actionId) {
        var task = new ChannelTask(type, Domain.FIN, List.of(remoteStep("consult", 1, null,
                action(actionId, true), List.of())));
        var result = evaluator.evaluate(task).orElseThrow();
        assertThat(result.verdict()).isEqualTo(Verdict.FULLY_IN_PERSON);
        assertThat(result.visitSteps()).hasSize(1);
        assertThat(result.steps().getFirst().reason()).isEqualTo(Reason.CONSULTATION);
    }

    @Test
    void 서명_수령_action불가_순으로_판정한다() {
        var action = action(ActionId.FIN_07_REISSUE_PICKUP, false);
        var signature = step("s", 1, null, action, List.of(), Delivery.IN_PERSON_REQUIRED, Signature.PHYSICAL_REQUIRED);
        var delivery = step("s", 1, null, action, List.of(), Delivery.IN_PERSON_REQUIRED, Signature.REMOTE_ALLOWED);
        var unsupported = remoteStep("s", 1, null, action, List.of());
        for (var entry : List.of(new Object[]{signature, Reason.PHYSICAL_SIGNATURE},
                new Object[]{delivery, Reason.PHYSICAL_PICKUP}, new Object[]{unsupported, Reason.UNSUPPORTED_ACTION})) {
            var result = evaluator.evaluate(new ChannelTask("FR-S-FIN-90", Domain.FIN, List.of((Step) entry[0]))).orElseThrow();
            assertThat(result.steps().getFirst().reason()).isEqualTo(entry[1]);
            assertThat(result.verdict()).isEqualTo(Verdict.FULLY_IN_PERSON);
        }
    }

    @ParameterizedTest
    @EnumSource(value = ActionId.class, names = {"CERT_AUTH", "VIDEO_CALL", "E_SIGNATURE"})
    void 게이트가_미지원이면_단계도_대면이다(ActionId id) {
        var step = remoteStep("s", 1, null, action(ActionId.FIN_04_TRANSFER, true), List.of(new Action(id, false, 7, List.of())));
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-FIN-04", Domain.FIN, List.of(step)))
                .orElseThrow().verdict()).isEqualTo(Verdict.FULLY_IN_PERSON);
    }

    @Test
    void 생활과_금융안내와_단계없는업무에는_판정이_없다() {
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-LIFE-01", Domain.LIFE, transfer().steps()))).isEmpty();
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-FIN-14", Domain.FIN, transfer().steps()))).isEmpty();
        assertThat(evaluator.evaluate(new ChannelTask("FR-S-FIN-04", Domain.FIN, List.of()))).isEmpty();
    }

    @Test
    void 대면보다_뒤에_있어도_선행조건을_만족한_비대면부터_처리한다() {
        var inPerson = remoteStep("visit", 1, null, action(ActionId.FIN_07_REISSUE_PICKUP, false), List.of());
        var independent = remoteStep("remote", 2, null, action(ActionId.FIN_07_REISSUE_APPLY, true), List.of());
        var dependent = remoteStep("later", 3, "visit", action(ActionId.FIN_07_REISSUE_APPLY, true), List.of());
        var result = evaluator.evaluate(new ChannelTask("FR-S-FIN-90", Domain.FIN, List.of(dependent, independent, inPerson))).orElseThrow();
        assertThat(result.readyRemoteSteps(Set.of())).extracting(it -> it.step().id()).containsExactly("remote");
        assertThat(result.readyRemoteSteps(Set.of("visit", "remote"))).extracting(it -> it.step().id()).containsExactly("later");
    }

    @Test
    void 중복단계와_존재하지않는_선행조건을_거부한다() {
        Step original = transfer().steps().getFirst();
        assertThatIllegalArgumentException().isThrownBy(() -> new ChannelTask("FR-S-FIN-04", Domain.FIN, List.of(original, original)));
        var invalid = remoteStep("s", 1, "missing", original.action(), List.of());
        assertThatIllegalArgumentException().isThrownBy(() -> new ChannelTask("FR-S-FIN-04", Domain.FIN, List.of(invalid)));
    }
}

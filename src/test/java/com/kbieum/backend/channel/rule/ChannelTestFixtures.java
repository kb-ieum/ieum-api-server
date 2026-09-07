package com.kbieum.backend.channel.rule;

import com.kbieum.backend.channel.master.ChannelTask;
import com.kbieum.backend.channel.master.ChannelTask.*;
import com.kbieum.backend.contract.action.ActionId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

final class ChannelTestFixtures {
    private ChannelTestFixtures() {}

    static MockEnvironment environment() {
        var environment = new MockEnvironment();
        try {
            new YamlPropertySourceLoader().load("app", new ClassPathResource("application.yaml"))
                    .forEach(source -> environment.getPropertySources().addLast(source));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return environment;
    }

    static ChannelRuleEvaluator rules() {
        return new ChannelRuleEvaluator(Binder.get(environment())
                .bind("app.channel.difficulty", ChannelRuleProperties.class).orElseThrow(IllegalStateException::new));
    }

    static Action action(ActionId id, boolean feasible, Field... fields) {
        return new Action(id, feasible, 0, List.of(fields));
    }

    static Action selfAuth() { return new Action(ActionId.SELF_AUTH, true, 2, List.of()); }

    static Step step(String id, int order, String precondition, Action action, List<Action> gates,
                     Delivery delivery, Signature signature) {
        return new Step(id, order, precondition, action, gates, delivery, signature, 10);
    }

    static Step remoteStep(String id, int order, String precondition, Action action, List<Action> gates) {
        return step(id, order, precondition, action, gates, Delivery.NOT_REQUIRED, Signature.NOT_REQUIRED);
    }

    static ChannelTask transfer() {
        return new ChannelTask("FR-S-FIN-04", Domain.FIN, List.of(remoteStep("transfer", 1, null,
                action(ActionId.FIN_04_TRANSFER, true, new Field(FieldType.REF, true), new Field(FieldType.MONEY, true)),
                List.of(selfAuth()))));
    }
}
